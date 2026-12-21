package com.campusnest.auth;

import java.time.Instant;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.auth.AccountDtos.ChangePasswordRequest;
import com.campusnest.auth.AccountDtos.RegisterRequest;
import com.campusnest.auth.AccountDtos.UpdateAccountRequest;
import com.campusnest.auth.AccountDtos.UserResponse;
import com.campusnest.common.error.ApiException;
import com.campusnest.common.security.LoginAttemptService;
import com.campusnest.owner.OwnerProfile;
import com.campusnest.owner.OwnerProfileRepository;
import com.campusnest.student.StudentProfile;
import com.campusnest.student.StudentProfileRepository;

@Service
public class AccountService {

    private final UserAccountRepository users;
    private final StudentProfileRepository studentProfiles;
    private final OwnerProfileRepository ownerProfiles;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttempts;
    private final AccountEmailService accountEmails;

    public AccountService(UserAccountRepository users, StudentProfileRepository studentProfiles,
            OwnerProfileRepository ownerProfiles, PasswordEncoder passwordEncoder, LoginAttemptService loginAttempts,
            AccountEmailService accountEmails) {
        this.users = users;
        this.studentProfiles = studentProfiles;
        this.ownerProfiles = ownerProfiles;
        this.passwordEncoder = passwordEncoder;
        this.loginAttempts = loginAttempts;
        this.accountEmails = accountEmails;
    }

    /**
     * Public self-registration. Only STUDENT and OWNER may register themselves;
     * administrator accounts are created from server configuration (AdminAccountInitializer).
     * The account and its profile row are saved in one transaction: both or neither.
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw ApiException.badRequest("ROLE_NOT_ALLOWED", "You can register as a student or a property owner.");
        }
        String email = UserAccount.normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists.");
        }

        UserAccount user = users.save(new UserAccount(email, passwordEncoder.encode(request.password()),
                request.role(), request.displayName()));

        if (user.getRole() == Role.STUDENT) {
            studentProfiles.save(new StudentProfile(user));
        } else {
            ownerProfiles.save(new OwnerProfile(user));
        }
        accountEmails.sendVerification(user.getId(), false); // B4
        return UserResponse.from(user);
    }

    /**
     * B1: a new account for someone who signed in with Google. Google confirmed the email, so it counts as
     * verified; the password is random (they can set one later with "Forgot your password?").
     */
    @Transactional
    public UserAccount registerFromGoogle(String email, String displayName, Role role, String googleSubject) {
        if (role == Role.ADMIN) {
            throw ApiException.badRequest("ROLE_NOT_ALLOWED", "You can register as a student or a property owner.");
        }
        String normalized = UserAccount.normalizeEmail(email);
        if (users.existsByEmail(normalized)) {
            throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists.");
        }
        String name = displayName == null || displayName.isBlank() ? normalized.substring(0, normalized.indexOf('@')) : displayName.trim();
        UserAccount user = users.save(new UserAccount(normalized, passwordEncoder.encode(AccountToken.newRawToken()), role,
                name.length() > 60 ? name.substring(0, 60) : name));
        user.linkGoogle(googleSubject);
        user.markEmailVerified(Instant.now());
        if (role == Role.STUDENT) {
            studentProfiles.save(new StudentProfile(user));
        } else {
            ownerProfiles.save(new OwnerProfile(user));
        }
        return user;
    }

    @Transactional
    public UserResponse recordSuccessfulLogin(Long userId) {
        UserAccount user = load(userId);
        user.recordLogin(Instant.now());
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getAccount(Long userId) {
        return UserResponse.from(load(userId));
    }

    @Transactional
    public UserResponse updateContactDetails(Long userId, UpdateAccountRequest request) {
        UserAccount user = load(userId);
        user.updateContactDetails(request.displayName(), request.phone());
        return UserResponse.from(user);
    }

    /** B7: an owner account found by email, or created for an owner whom staff are helping (created = true). */
    public record AssistedOwner(UserAccount user, boolean created) {
    }

    /**
     * B7: finds the owner account for this email, or creates one. A created account gets a random password
     * nobody knows; the owner chooses their own through the link in the welcome email.
     */
    @Transactional
    public AssistedOwner findOrCreateOwner(String email, String displayName, String phone) {
        String normalized = UserAccount.normalizeEmail(email);
        UserAccount existing = users.findByEmail(normalized).orElse(null);
        if (existing != null) {
            if (existing.getRole() != Role.OWNER) {
                throw ApiException.conflict("NOT_AN_OWNER", "This email belongs to a " + existing.getRole().name().toLowerCase()
                        + " account, not a property owner.");
            }
            if (!existing.isActive()) {
                throw ApiException.conflict("ACCOUNT_SUSPENDED", "This owner's account is suspended.");
            }
            return new AssistedOwner(existing, false);
        }
        UserAccount user = users.save(new UserAccount(normalized,
                passwordEncoder.encode(AccountToken.newRawToken()), Role.OWNER, displayName));
        user.updateContactDetails(displayName, phone);
        ownerProfiles.save(new OwnerProfile(user));
        return new AssistedOwner(user, true);
    }

    /**
     * Change password while logged in. The current password must be given, so someone using a
     * session left open on a shared computer cannot take over the account. Wrong current passwords
     * count towards the same lock-out as wrong logins. Every other session is ended afterwards.
     */
    @Transactional
    public Instant changePassword(Long userId, ChangePasswordRequest request) {
        UserAccount user = load(userId);
        if (loginAttempts.isBlocked(user.getEmail())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS",
                    "Too many wrong passwords. Please wait 15 minutes and try again.");
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            loginAttempts.recordFailure(user.getEmail());
            throw new ApiException(HttpStatus.BAD_REQUEST, "WRONG_PASSWORD", "Your current password is not correct.",
                    Map.of("currentPassword", "is not your current password"));
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SAME_PASSWORD", "Choose a password you are not using now.",
                    Map.of("newPassword", "must be different from your current password"));
        }
        loginAttempts.reset(user.getEmail());
        Instant now = Instant.now();
        user.changePassword(passwordEncoder.encode(request.newPassword()), now);
        return now;
    }

    private UserAccount load(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found."));
    }
}
