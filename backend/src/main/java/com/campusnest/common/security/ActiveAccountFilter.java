package com.campusnest.common.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.campusnest.auth.AccountGate;
import com.campusnest.auth.AccountStatus;
import com.campusnest.auth.AppUserPrincipal;
import com.campusnest.auth.UserAccountRepository;
import com.campusnest.common.error.ApiError;
import com.campusnest.common.web.JsonResponseWriter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * The session remembers who logged in, but an admin may suspend that account afterwards.
 * On every request from a logged-in user, this filter re-checks the account status in the
 * database and ends the session immediately if the account is no longer active, or if the
 * password was changed after this session logged in (B2/B3: a password change signs out everywhere).
 */
public class ActiveAccountFilter extends OncePerRequestFilter {

    private final UserAccountRepository users;
    private final JsonResponseWriter json;

    public ActiveAccountFilter(UserAccountRepository users, JsonResponseWriter json) {
        this.users = users;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserPrincipal principal) {
            AccountGate gate = users.findGateById(principal.getId()).orElse(null); // null: account deleted
            if (gate == null || gate.status() != AccountStatus.ACTIVE) {
                end(request, response, new ApiError("ACCOUNT_SUSPENDED",
                        "This account has been suspended. Contact CampusNest support."));
                return;
            }
            HttpSession session = request.getSession(false);
            if (gate.credentialsChangedAt() != null && session != null
                    && SessionTimes.authenticatedAt(session) < gate.credentialsChangedAt().toEpochMilli()) {
                end(request, response, new ApiError("SESSION_ENDED",
                        "The password of this account was changed, so you were logged out. Please log in again."));
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void end(HttpServletRequest request, HttpServletResponse response, ApiError error) throws IOException {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        json.write(response, HttpStatus.UNAUTHORIZED.value(), error);
    }
}
