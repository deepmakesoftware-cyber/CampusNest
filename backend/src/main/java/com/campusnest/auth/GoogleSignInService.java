package com.campusnest.auth;

import java.io.Serializable;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * B1: decides what happens after Google says who someone is. Rules:
 * - Google must have confirmed the email address; otherwise we refuse (anyone could type any email).
 * - A Google account already linked to a CampusNest account logs into that account.
 * - Otherwise an account with the same email is linked to this Google account and logged in (Google proved
 *   the person owns that address), unless it is already linked to a DIFFERENT Google account.
 * - Nobody yet: the person must choose student or owner first (pending sign-up, kept in their session).
 * - Suspended accounts are refused, as with a password login.
 */
@Service
public class GoogleSignInService {

    public enum Kind { SIGNED_IN, NEEDS_ROLE, REFUSED_UNVERIFIED, REFUSED_SUSPENDED, REFUSED_OTHER_GOOGLE }

    public record Outcome(Kind kind, UserAccount user, Pending pending) {
    }

    /** A Google sign-in waiting for the person to choose student or owner. Stored in the HTTP session. */
    public record Pending(String email, String name, String subject) implements Serializable {
    }

    private final UserAccountRepository users;

    public GoogleSignInService(UserAccountRepository users) {
        this.users = users;
    }

    @Transactional
    public Outcome signIn(String email, boolean emailVerified, String name, String subject) {
        if (!emailVerified || email == null || subject == null) {
            return new Outcome(Kind.REFUSED_UNVERIFIED, null, null);
        }
        UserAccount user = users.findByGoogleSubject(subject)
                .or(() -> users.findByEmail(UserAccount.normalizeEmail(email)))
                .orElse(null);
        if (user == null) {
            return new Outcome(Kind.NEEDS_ROLE, null, new Pending(UserAccount.normalizeEmail(email), name, subject));
        }
        if (user.getGoogleSubject() != null && !user.getGoogleSubject().equals(subject)) {
            return new Outcome(Kind.REFUSED_OTHER_GOOGLE, null, null);
        }
        if (!user.isActive()) {
            return new Outcome(Kind.REFUSED_SUSPENDED, null, null);
        }
        Instant now = Instant.now();
        user.linkGoogle(subject);
        user.markEmailVerified(now);
        user.recordLogin(now);
        return new Outcome(Kind.SIGNED_IN, user, null);
    }
}
