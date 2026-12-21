package com.campusnest.common.security;

import java.io.IOException;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;

import com.campusnest.auth.AppUserPrincipal;
import com.campusnest.auth.GoogleSignInService;
import com.campusnest.auth.GoogleSignInService.Outcome;
import com.campusnest.auth.Role;
import com.campusnest.auth.UserAccount;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * B1: where the browser lands after Google. Google's login is swapped for a normal CampusNest session (the
 * same principal as a password login), or the person is sent to choose a role, or back to the login page with
 * the reason. Only used when a Google client is configured (see SecurityConfig).
 */
@Component
public class GoogleLoginHandler implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    public static final String PENDING = "campusnest.googlePending";

    private final GoogleSignInService google;
    private final LoginAttemptService loginAttempts;
    private final String frontendUrl;
    private final HttpSessionSecurityContextRepository contexts = new HttpSessionSecurityContextRepository();

    public GoogleLoginHandler(GoogleSignInService google, LoginAttemptService loginAttempts,
            @Value("${campusnest.frontend-url}") String frontendUrl) {
        this.google = google;
        this.loginAttempts = loginAttempts;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException {
        OAuth2User g = (OAuth2User) authentication.getPrincipal();
        Object verified = g.getAttribute("email_verified");
        Outcome o = google.signIn(g.getAttribute("email"),
                Boolean.TRUE.equals(verified) || "true".equals(String.valueOf(verified)),
                g.getAttribute("name"), g.getAttribute("sub"));
        switch (o.kind()) {
            case SIGNED_IN -> {
                logIn(o.user(), request, response, loginAttempts);
                response.sendRedirect(frontendUrl + home(o.user().getRole()));
            }
            case NEEDS_ROLE -> {
                logOut(request, response);
                request.getSession().setAttribute(PENDING, o.pending());
                response.sendRedirect(frontendUrl + "/welcome/google");
            }
            default -> {
                logOut(request, response);
                String reason = switch (o.kind()) {
                    case REFUSED_SUSPENDED -> "suspended";
                    case REFUSED_OTHER_GOOGLE -> "other";
                    default -> "unverified";
                };
                response.sendRedirect(frontendUrl + "/login?google=" + reason);
            }
        }
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException exception) throws IOException {
        response.sendRedirect(frontendUrl + "/login?google=error");
    }

    /** Puts a CampusNest login into the session, exactly as a password login would. */
    public static void logIn(UserAccount user, HttpServletRequest request, HttpServletResponse response,
            LoginAttemptService loginAttempts) {
        AppUserPrincipal principal = AppUserPrincipal.from(user);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context, request, response);
        SessionTimes.markAuthenticated(request.getSession(), Instant.now());
        loginAttempts.reset(user.getEmail());
    }

    private void logOut(HttpServletRequest request, HttpServletResponse response) {
        SecurityContext empty = SecurityContextHolder.createEmptyContext();
        SecurityContextHolder.setContext(empty);
        contexts.saveContext(empty, request, response);
    }

    private static String home(Role role) {
        return switch (role) {
            case STUDENT -> "/student";
            case OWNER -> "/owner";
            case ADMIN -> "/admin";
        };
    }
}
