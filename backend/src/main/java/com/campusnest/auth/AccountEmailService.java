package com.campusnest.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.common.error.ApiException;
import com.campusnest.common.security.LoginAttemptService;
import com.campusnest.mail.Mailer;

/**
 * B3 forgot password and B4 email verification: both send a one-time link to the account's email.
 *
 * Reset: the request always gets the same answer whether or not the email has an account (no way to discover
 * who is registered); at most 3 reset emails per account per hour; a link works once, for 30 minutes, and
 * asking again cancels older links. Using it changes the password, ends every session (credentials_changed_at)
 * and also verifies the email (the person proved they read it).
 * Verify: sent on registration and on request (at most 3 per hour); a link works once, for 24 hours.
 */
@Service
public class AccountEmailService {

    static final Duration RESET_LIFETIME = Duration.ofMinutes(30);
    static final Duration VERIFY_LIFETIME = Duration.ofHours(24);
    static final int PER_HOUR = 3;

    private final UserAccountRepository users;
    private final AccountTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttempts;
    private final Mailer mailer;
    private final String frontendUrl;

    public AccountEmailService(UserAccountRepository users, AccountTokenRepository tokens,
            PasswordEncoder passwordEncoder, LoginAttemptService loginAttempts, Mailer mailer,
            @Value("${campusnest.frontend-url}") String frontendUrl) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.loginAttempts = loginAttempts;
        this.mailer = mailer;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    // ---------- B3 ----------

    @Transactional
    public void requestPasswordReset(String email) {
        UserAccount user = users.findByEmail(UserAccount.normalizeEmail(email)).orElse(null);
        if (user == null || !user.isActive() || tooMany(user, AccountToken.Purpose.RESET_PASSWORD)) {
            return; // same answer as success: never reveal whether an account exists
        }
        Instant now = Instant.now();
        tokens.findByUserIdAndPurposeAndUsedAtIsNull(user.getId(), AccountToken.Purpose.RESET_PASSWORD)
                .forEach(t -> t.use(now)); // only the newest link works
        String raw = AccountToken.newRawToken();
        tokens.save(new AccountToken(user, AccountToken.Purpose.RESET_PASSWORD, raw, RESET_LIFETIME));
        mailer.send(user.getEmail(), "Reset your CampusNest password", """
                Hello %s,

                Someone (hopefully you) asked to reset the password of your CampusNest account.
                To choose a new password, open this link within 30 minutes:

                %s/reset-password?token=%s

                If you did not ask for this, ignore this email: your password stays the same.

                CampusNest
                """.formatted(user.getDisplayName(), frontendUrl, raw), "RESET_PASSWORD");
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        AccountToken token = usable(rawToken, AccountToken.Purpose.RESET_PASSWORD);
        UserAccount user = token.getUser();
        Instant now = Instant.now();
        token.use(now);
        user.changePassword(passwordEncoder.encode(newPassword), now);
        user.markEmailVerified(now);
        loginAttempts.reset(user.getEmail());
    }

    // ---------- B4 ----------

    /** Sends a verification link. On registration quietly; on request, refuses when verified or too often. */
    @Transactional
    public void sendVerification(Long userId, boolean onRequest) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found."));
        if (user.isEmailVerified()) {
            if (onRequest) {
                throw ApiException.conflict("ALREADY_VERIFIED", "Your email address is already verified.");
            }
            return;
        }
        if (tooMany(user, AccountToken.Purpose.VERIFY_EMAIL)) {
            if (onRequest) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_EMAILS",
                        "We have sent 3 emails in the last hour. Please check your inbox (and spam folder) first.");
            }
            return;
        }
        String raw = AccountToken.newRawToken();
        tokens.save(new AccountToken(user, AccountToken.Purpose.VERIFY_EMAIL, raw, VERIFY_LIFETIME));
        mailer.send(user.getEmail(), "Confirm your email address for CampusNest", """
                Hello %s,

                Please confirm that this is your email address by opening this link within 24 hours:

                %s/verify-email?token=%s

                If you did not create a CampusNest account, ignore this email.

                CampusNest
                """.formatted(user.getDisplayName(), frontendUrl, raw), "VERIFY_EMAIL");
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        AccountToken token = usable(rawToken, AccountToken.Purpose.VERIFY_EMAIL);
        Instant now = Instant.now();
        token.use(now);
        token.getUser().markEmailVerified(now);
    }

    // ---------- B7 ----------

    static final Duration WELCOME_LIFETIME = Duration.ofDays(7);

    /** Tells an owner that CampusNest staff prepared a listing for them; a new account also gets a set-password link. */
    @Transactional
    public void sendAssistedListing(UserAccount owner, boolean newAccount, String title, long listingId) {
        String listingLink = frontendUrl + "/owner/listings/" + listingId;
        String body;
        if (newAccount) {
            String raw = AccountToken.newRawToken();
            tokens.save(new AccountToken(owner, AccountToken.Purpose.RESET_PASSWORD, raw, WELCOME_LIFETIME));
            body = """
                    Hello %s,

                    As agreed with you, CampusNest has prepared a listing draft for your accommodation, "%s",
                    and created a CampusNest account for you with this email address.

                    1. Choose your password (this link works once, for 7 days):
                       %s/reset-password?token=%s
                    2. Log in, check every detail of the draft, add photos, and press "Submit for review":
                       %s

                    Nothing is shown to students until you submit it and CampusNest has reviewed it.
                    If you did not agree to this, ignore this email; the draft stays private.

                    CampusNest
                    """.formatted(owner.getDisplayName(), title, frontendUrl, raw, listingLink);
        } else {
            body = """
                    Hello %s,

                    As agreed with you, CampusNest has prepared a listing draft for your accommodation, "%s".
                    Please log in, check every detail, and press "Submit for review":
                    %s

                    Nothing is shown to students until you submit it and CampusNest has reviewed it.

                    CampusNest
                    """.formatted(owner.getDisplayName(), title, listingLink);
        }
        mailer.send(owner.getEmail(), "CampusNest has prepared a listing for you", body, "ASSISTED_LISTING");
    }

    // ---------- shared ----------

    private boolean tooMany(UserAccount user, AccountToken.Purpose purpose) {
        return tokens.countByUserIdAndPurposeAndCreatedAtAfter(user.getId(), purpose,
                Instant.now().minus(Duration.ofHours(1))) >= PER_HOUR;
    }

    private AccountToken usable(String rawToken, AccountToken.Purpose purpose) {
        AccountToken token = rawToken == null || rawToken.isBlank() ? null
                : tokens.findByTokenHashAndPurpose(AccountToken.hash(rawToken.trim()), purpose).orElse(null);
        if (token == null || !token.usable(Instant.now()) || !token.getUser().isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TOKEN_INVALID",
                    "This link has expired or has already been used. Please ask for a new one.",
                    Map.of("token", "is expired or already used"));
        }
        return token;
    }
}
