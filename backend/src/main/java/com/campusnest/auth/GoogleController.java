package com.campusnest.auth;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.auth.AccountDtos.UserResponse;
import com.campusnest.auth.GoogleSignInService.Pending;
import com.campusnest.common.error.ApiException;
import com.campusnest.common.security.GoogleLoginHandler;
import com.campusnest.common.security.LoginAttemptService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** B1: is Google sign-in set up, and finishing a first Google sign-in (choose student or owner). Public. */
@RestController
public class GoogleController {

    private final ObjectProvider<ClientRegistrationRepository> clients;
    private final AccountService accounts;
    private final LoginAttemptService loginAttempts;

    public GoogleController(ObjectProvider<ClientRegistrationRepository> clients, AccountService accounts,
            LoginAttemptService loginAttempts) {
        this.clients = clients;
        this.accounts = accounts;
        this.loginAttempts = loginAttempts;
    }

    public record Status(boolean enabled) {
    }

    @GetMapping("/api/v1/auth/google")
    public Status status() {
        return new Status(clients.getIfAvailable() != null);
    }

    public record PendingView(String email, String name) {
    }

    @GetMapping("/api/v1/auth/google/pending")
    public PendingView pending(HttpServletRequest request) {
        Pending p = pending(request.getSession(false));
        return new PendingView(p.email(), p.name());
    }

    public record CompleteRequest(@NotNull Role role) {
    }

    @PostMapping("/api/v1/auth/google/complete")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse complete(@Valid @RequestBody CompleteRequest body, HttpServletRequest request,
            HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        Pending p = pending(session);
        UserAccount user = accounts.registerFromGoogle(p.email(), p.name(), body.role(), p.subject());
        session.removeAttribute(GoogleLoginHandler.PENDING);
        request.changeSessionId(); // a new login gets a new session id (session fixation)
        GoogleLoginHandler.logIn(user, request, response, loginAttempts);
        return UserResponse.from(user);
    }

    private static Pending pending(HttpSession session) {
        Object p = session == null ? null : session.getAttribute(GoogleLoginHandler.PENDING);
        if (!(p instanceof Pending pending)) {
            throw ApiException.notFound("NO_GOOGLE_SIGN_IN", "Please start again with \"Continue with Google\".");
        }
        return pending;
    }
}
