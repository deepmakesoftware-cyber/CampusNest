package com.campusnest.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** B3 forgot password and B4 email verification. The first three are public (the person is not logged in). */
@RestController
public class AccountEmailController {

    private final AccountEmailService emails;

    public AccountEmailController(AccountEmailService emails) {
        this.emails = emails;
    }

    public record ResetRequest(@NotBlank @Email @Size(max = 254) String email) {
    }

    public record ResetConfirm(@NotBlank @Size(max = 100) String token, @NotBlank @Size(min = 8, max = 72) String newPassword) {
    }

    public record VerifyRequest(@NotBlank @Size(max = 100) String token) {
    }

    /** Always 202, whether or not the email has an account. */
    @PostMapping("/api/v1/auth/password-reset/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestReset(@Valid @RequestBody ResetRequest body) {
        emails.requestPasswordReset(body.email());
    }

    @PostMapping("/api/v1/auth/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmReset(@Valid @RequestBody ResetConfirm body) {
        emails.resetPassword(body.token(), body.newPassword());
    }

    @PostMapping("/api/v1/auth/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@Valid @RequestBody VerifyRequest body) {
        emails.verifyEmail(body.token());
    }

    @PostMapping("/api/v1/users/me/verification-email")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resend(@AuthenticationPrincipal AppUserPrincipal me) {
        emails.sendVerification(me.getId(), true);
    }
}
