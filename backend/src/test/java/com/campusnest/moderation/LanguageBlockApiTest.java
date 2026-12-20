package com.campusnest.moderation;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import com.campusnest.auth.Role;
import com.campusnest.support.ListingTestSupport;
import com.jayway.jsonpath.JsonPath;

/** B13: abusive language is refused in messages, reviews and profiles, and repeat attempts reach administrators. */
class LanguageBlockApiTest extends ListingTestSupport {

    @Autowired
    private LanguageBlockRepository blocks;

    private ResultActions enquire(MockHttpSession student, long listingId, String message) throws Exception {
        return mockMvc.perform(post("/api/v1/student/enquiries").with(csrf()).session(student)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("listingId", listingId, "message", message))));
    }

    @Test
    void abusiveMessagesAreRefusedNotSentAndShownToAdministrators() throws Exception {
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        MockHttpSession admin = createAdminAndLogin();
        MockHttpSession student = registerAndLogin(Role.STUDENT);
        long listingId = publishedListing(owner, admin);

        enquire(student, listingId, "Is the room free, you b1tch?")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INAPPROPRIATE_LANGUAGE"))
                .andExpect(jsonPath("$.message").value(containsString("b****")))
                .andExpect(jsonPath("$.fields.message").exists());
        // Nothing reached the owner.
        mockMvc.perform(get("/api/v1/owner/enquiries").session(owner)).andExpect(jsonPath("$", hasSize(0)));

        // A clean message goes through; an abusive reply in the same thread is refused.
        String started = enquire(student, listingId, "Is a double room free from June?")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long enquiryId = ((Number) JsonPath.read(started, "$.id")).longValue();
        mockMvc.perform(post("/api/v1/enquiries/" + enquiryId + "/messages").with(csrf()).session(student)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"f.u.c.k this\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INAPPROPRIATE_LANGUAGE"));

        // Reviews are checked too.
        mockMvc.perform(put("/api/v1/student/listings/" + listingId + "/review").with(csrf()).session(student)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":1,\"comment\":\"Owner is a chutiya\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INAPPROPRIATE_LANGUAGE"));

        // Three refusals recorded, none of them storing the text itself.
        String studentId = JsonPath.read(mockMvc.perform(get("/api/v1/auth/me").session(student))
                .andReturn().getResponse().getContentAsString(), "$.id").toString();
        org.assertj.core.api.Assertions.assertThat(blocks.countByUserIdAndCreatedAtAfter(Long.valueOf(studentId),
                java.time.Instant.now().minusSeconds(60))).isEqualTo(3);

        // The administrator's "flagged for language" list shows the student with masked terms and areas.
        mockMvc.perform(get("/api/v1/admin/users?flagged=language").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(Long.valueOf(studentId)))
                .andExpect(jsonPath("$.items[0].language.count").value(3))
                .andExpect(jsonPath("$.items[0].language.areas", hasItem("message")))
                .andExpect(jsonPath("$.items[0].language.areas", hasItem("review")))
                .andExpect(jsonPath("$.items[0].language.maskedTerms", hasItem("b****")));
        // Students cannot see that list.
        mockMvc.perform(get("/api/v1/admin/users?flagged=language").session(student)).andExpect(status().isForbidden());
    }

    @Test
    void ordinaryTextWithLookAlikeNamesIsAccepted() throws Exception {
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        MockHttpSession admin = createAdminAndLogin();
        MockHttpSession student = registerAndLogin(Role.STUDENT);
        long listingId = publishedListing(owner, admin);

        enquire(student, listingId, "Hi, I'm Rohan Shitole from the MCA class. Is the room near Bhosale Niwas?")
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/users/me").with(csrf()).session(student).contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\":\"Asha Randive\"}")).andExpect(status().isOk());
    }

    @Test
    void displayNamesAreChecked() throws Exception {
        MockHttpSession student = registerAndLogin(Role.STUDENT);
        mockMvc.perform(put("/api/v1/users/me").with(csrf()).session(student).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"BSDK king\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INAPPROPRIATE_LANGUAGE"))
                .andExpect(jsonPath("$.fields.displayName").exists());
    }
}
