package com.campusnest.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import com.campusnest.mail.OutboxEmail;
import com.campusnest.mail.OutboxEmailRepository;
import com.campusnest.support.ApiTestSupport;

/** B3 forgot password and B4 email verification, reading the links from the outbox (no SMTP in tests). */
class AccountEmailApiTest extends ApiTestSupport {

    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]{43})");

    @Autowired
    private OutboxEmailRepository outbox;

    private String latestToken(String email, String purpose) {
        List<OutboxEmail> mails = outbox.findByToAddressOrderByCreatedAtDesc(email).stream()
                .filter(m -> m.getPurpose().equals(purpose)).toList();
        assertThat(mails).isNotEmpty();
        Matcher m = TOKEN.matcher(mails.get(0).getBody());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private org.springframework.test.web.servlet.ResultActions postJson(String url, String json) throws Exception {
        return mockMvc.perform(post(url).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void forgotPasswordSendsALinkThatWorksOnceAndEndsOldSessions() throws Exception {
        String email = uniqueEmail();
        register(email, Role.STUDENT);
        MockHttpSession oldSession = login(email, PASSWORD);

        postJson("/api/v1/auth/password-reset/request", "{\"email\":\"" + email.toUpperCase() + "\"}")
                .andExpect(status().isAccepted());
        String token = latestToken(email, "RESET_PASSWORD");

        postJson("/api/v1/auth/password-reset/confirm", "{\"token\":\"" + token + "\",\"newPassword\":\"reset-pass-777\"}")
                .andExpect(status().isNoContent());
        // The link works only once.
        postJson("/api/v1/auth/password-reset/confirm", "{\"token\":\"" + token + "\",\"newPassword\":\"again-pass-888\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("TOKEN_INVALID"));

        assertThat(attemptLogin(email, PASSWORD).getResponse().getStatus()).isEqualTo(401);
        MockHttpSession fresh = login(email, "reset-pass-777");
        mockMvc.perform(get("/api/v1/auth/me").session(fresh))
                .andExpect(jsonPath("$.emailVerified").value(true)); // reading the email proves the address
        mockMvc.perform(get("/api/v1/auth/me").session(oldSession)).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownEmailsGetTheSameAnswerAndNoEmail() throws Exception {
        String nobody = uniqueEmail();
        postJson("/api/v1/auth/password-reset/request", "{\"email\":\"" + nobody + "\"}").andExpect(status().isAccepted());
        assertThat(outbox.findByToAddressOrderByCreatedAtDesc(nobody)).isEmpty();
    }

    @Test
    void askingAgainCancelsTheOlderLinkAndRequestsAreLimited() throws Exception {
        String email = uniqueEmail();
        register(email, Role.OWNER);
        postJson("/api/v1/auth/password-reset/request", "{\"email\":\"" + email + "\"}");
        String first = latestToken(email, "RESET_PASSWORD");
        postJson("/api/v1/auth/password-reset/request", "{\"email\":\"" + email + "\"}");
        postJson("/api/v1/auth/password-reset/confirm", "{\"token\":\"" + first + "\",\"newPassword\":\"reset-pass-777\"}")
                .andExpect(status().isBadRequest());

        postJson("/api/v1/auth/password-reset/request", "{\"email\":\"" + email + "\"}");
        postJson("/api/v1/auth/password-reset/request", "{\"email\":\"" + email + "\"}"); // 4th in an hour: no email
        long resets = outbox.findByToAddressOrderByCreatedAtDesc(email).stream()
                .filter(m -> m.getPurpose().equals("RESET_PASSWORD")).count();
        assertThat(resets).isEqualTo(AccountEmailService.PER_HOUR);
    }

    @Test
    void registrationSendsAVerificationLink() throws Exception {
        String email = uniqueEmail();
        register(email, Role.STUDENT);
        MockHttpSession session = login(email, PASSWORD);
        mockMvc.perform(get("/api/v1/auth/me").session(session)).andExpect(jsonPath("$.emailVerified").value(false));

        postJson("/api/v1/auth/verify-email", "{\"token\":\"" + latestToken(email, "VERIFY_EMAIL") + "\"}")
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/auth/me").session(session)).andExpect(jsonPath("$.emailVerified").value(true));
        mockMvc.perform(post("/api/v1/users/me/verification-email").with(csrf()).session(session))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_VERIFIED"));
    }

    @Test
    void resendingIsLimitedAndBadTokensAreRefused() throws Exception {
        MockHttpSession session = registerAndLogin(Role.OWNER); // registration sent email 1
        mockMvc.perform(post("/api/v1/users/me/verification-email").with(csrf()).session(session)).andExpect(status().isAccepted());
        mockMvc.perform(post("/api/v1/users/me/verification-email").with(csrf()).session(session)).andExpect(status().isAccepted());
        mockMvc.perform(post("/api/v1/users/me/verification-email").with(csrf()).session(session))
                .andExpect(status().isTooManyRequests());
        postJson("/api/v1/auth/verify-email", "{\"token\":\"not-a-real-token\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("TOKEN_INVALID"));
    }

    @Test
    void adminsCanReadTheOutboxInTheLocalDemo() throws Exception {
        String email = uniqueEmail();
        register(email, Role.STUDENT);
        mockMvc.perform(get("/api/v1/admin/outbox").session(createAdminAndLogin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sendsRealEmail").value(false))
                .andExpect(jsonPath("$.emails[0].body").exists());
        mockMvc.perform(get("/api/v1/admin/outbox").session(registerAndLogin(Role.STUDENT))).andExpect(status().isForbidden());
    }
}
