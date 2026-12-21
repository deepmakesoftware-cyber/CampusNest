package com.campusnest.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import com.campusnest.auth.GoogleSignInService.Kind;
import com.campusnest.auth.GoogleSignInService.Pending;
import com.campusnest.common.security.GoogleLoginHandler;
import com.campusnest.support.ApiTestSupport;

/** B1: what happens after Google confirms who someone is (Google itself is not called in tests). */
class GoogleSignInApiTest extends ApiTestSupport {

    @Autowired
    private GoogleSignInService google;

    private static String sub() {
        return "google-" + UUID.randomUUID();
    }

    @Test
    void googleSignInIsOffUntilAClientIsConfigured() throws Exception {
        mockMvc.perform(get("/api/v1/auth/google")).andExpect(jsonPath("$.enabled").value(false));
    }

    @Test
    void theRulesForWhoMaySignInWithGoogle() throws Exception {
        String email = uniqueEmail();
        assertThat(google.signIn(email, false, "X", sub()).kind()).isEqualTo(Kind.REFUSED_UNVERIFIED);
        assertThat(google.signIn(email, true, "X", sub()).kind()).isEqualTo(Kind.NEEDS_ROLE);

        // An existing password account with the same email is linked and logged in.
        register(email, Role.STUDENT);
        String subject = sub();
        var outcome = google.signIn(email.toUpperCase(), true, "X", subject);
        assertThat(outcome.kind()).isEqualTo(Kind.SIGNED_IN);
        UserAccount linked = users.findByEmail(email).orElseThrow();
        assertThat(linked.getGoogleSubject()).isEqualTo(subject);
        assertThat(linked.isEmailVerified()).isTrue();
        // ...and a different Google account claiming that email is refused.
        assertThat(google.signIn(email, true, "X", sub()).kind()).isEqualTo(Kind.REFUSED_OTHER_GOOGLE);

        linked.suspend("test");
        users.save(linked);
        assertThat(google.signIn(email, true, "X", subject).kind()).isEqualTo(Kind.REFUSED_SUSPENDED);
    }

    @Test
    void aFirstGoogleSignInFinishesByChoosingARole() throws Exception {
        String email = uniqueEmail();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(GoogleLoginHandler.PENDING, new Pending(email, "Kiran Shah", sub()));

        mockMvc.perform(get("/api/v1/auth/google/pending").session(session))
                .andExpect(jsonPath("$.email").value(email));
        mockMvc.perform(post("/api/v1/auth/google/complete").with(csrf()).session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/auth/google/complete").with(csrf()).session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"OWNER\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andExpect(jsonPath("$.emailVerified").value(true));

        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Kiran Shah"));
        // The pending sign-up is used up.
        mockMvc.perform(get("/api/v1/auth/google/pending").session(session)).andExpect(status().isNotFound());
    }

    @Test
    void withoutAPendingGoogleSignInThereIsNothingToComplete() throws Exception {
        mockMvc.perform(post("/api/v1/auth/google/complete").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"STUDENT\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NO_GOOGLE_SIGN_IN"));
    }
}
