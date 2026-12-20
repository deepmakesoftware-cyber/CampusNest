package com.campusnest.common.security;

import java.time.Instant;

import jakarta.servlet.http.HttpSession;

/**
 * Remembers in the session when its user last proved who they are (logged in, or changed their
 * password in this session). ActiveAccountFilter ends sessions that are older than the account's
 * last password change.
 */
public final class SessionTimes {

    static final String AUTHENTICATED_AT = "campusnest.authenticatedAt";

    private SessionTimes() {
    }

    public static void markAuthenticated(HttpSession session, Instant when) {
        session.setAttribute(AUTHENTICATED_AT, when.toEpochMilli());
    }

    /** Sessions created before this attribute existed fall back to their creation time. */
    static long authenticatedAt(HttpSession session) {
        Object value = session.getAttribute(AUTHENTICATED_AT);
        return value instanceof Long millis ? millis : session.getCreationTime();
    }
}
