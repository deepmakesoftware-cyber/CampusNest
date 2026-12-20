package com.campusnest.auth;

import java.time.Instant;

/** The two facts checked on every logged-in request: is the account active, and when did its password change. */
public record AccountGate(AccountStatus status, Instant credentialsChangedAt) {
}
