package com.campusnest.recovery;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import com.campusnest.auth.Role;
import com.campusnest.common.Dates;
import com.campusnest.support.ListingTestSupport;
import com.jayway.jsonpath.JsonPath;

/** B16: alerts when a place the student was counting on falls through, alternatives, and urgent messages. */
class RecoveryApiTest extends ListingTestSupport {

    private static final String R = "/api/v1/student/recovery";

    private MockHttpSession readyStudent() throws Exception {
        MockHttpSession s = registerAndLogin(Role.STUDENT);
        mockMvc.perform(put("/api/v1/student/profile").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                .content("{\"collegeId\":1}")).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/student/preferences").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"budgetMax":11000,"maxCommuteMinutes":30,"commuteMode":"ANY","roomChoices":["DOUBLE"],
                         "mustHaveAmenities":["WIFI"],"niceToHaveAmenities":[]}
                        """)).andExpect(status().isOk());
        return s;
    }

    private long roomId(MockHttpSession owner, long listingId) throws Exception {
        String body = mockMvc.perform(get(OWNER_LISTINGS + "/" + listingId).session(owner)).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.rooms[0].id")).longValue();
    }

    private ResultActions beds(MockHttpSession owner, long listingId, int beds, String nextFree) throws Exception {
        Map<String, Object> room = new HashMap<>(Map.of("roomId", roomId(owner, listingId), "bedsAvailable", beds));
        if (nextFree != null) {
            room.put("nextFreeOn", nextFree);
        }
        return mockMvc.perform(patch(OWNER_LISTINGS + "/" + listingId + "/availability").with(csrf()).session(owner)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("rooms", List.of(room)))));
    }

    private ResultActions urgent(MockHttpSession student, List<Long> ids, String message) throws Exception {
        return mockMvc.perform(post(R + "/messages").with(csrf()).session(student).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("listingIds", ids, "message", message))));
    }

    @Test
    void placesThatFallThroughRaiseAlertsAndSimilarPlacesAreOffered() throws Exception {
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        MockHttpSession admin = createAdminAndLogin();
        MockHttpSession student = readyStudent();
        long wanted = publishedWithToken(owner, admin, token(), l -> { });
        long similar = publishedWithToken(owner, admin, token(), l -> l.put("shortStayNightlyRate", 600));
        mockMvc.perform(put("/api/v1/student/saved/" + wanted).with(csrf()).session(student)).andExpect(status().isNoContent());

        mockMvc.perform(get(R + "/alerts").session(student)).andExpect(jsonPath("$", hasSize(0)));

        // The owner fills the last bed: the student is told, with the owner's "next free" date.
        String nextFree = Dates.today().plusDays(10).toString();
        beds(owner, wanted, 0, nextFree).andExpect(status().isOk());
        mockMvc.perform(get(R + "/alerts").session(student))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].listingId").value(wanted))
                .andExpect(jsonPath("$[0].kind").value("FULL"))
                .andExpect(jsonPath("$[0].saved").value(true))
                .andExpect(jsonPath("$[0].nextFreeOn").value(nextFree));

        // Dismissed alerts stay hidden until the listing changes again.
        mockMvc.perform(post(R + "/alerts/" + wanted + "/dismiss").with(csrf()).session(student)).andExpect(status().isNoContent());
        mockMvc.perform(get(R + "/alerts").session(student)).andExpect(jsonPath("$", hasSize(0)));
        Thread.sleep(5); // the next status change must be later than the dismissal
        adminAction(admin, wanted, "suspend", "Reported as not matching the photos").andExpect(status().isOk());
        mockMvc.perform(get(R + "/alerts").session(student))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].kind").value("NO_LONGER_LISTED"))
                .andExpect(jsonPath("$[0].reason").doesNotExist());

        // Alternatives: the student's own recommendations, compared with the place that fell through.
        String sim = "$.items[?(@.listing.listingId == " + similar + ")]";
        mockMvc.perform(get(R + "/alternatives?failedListingId=" + wanted).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.failed.listingId").value(wanted))
                .andExpect(jsonPath("$.failed.stillListed").value(false))
                .andExpect(jsonPath("$.items[*].listing.listingId", not(hasItem((int) wanted))))
                .andExpect(jsonPath(sim + ".kmFromFailed").value(hasItem(0.0)))
                .andExpect(jsonPath(sim + ".costDifference").value(hasItem(0)))
                .andExpect(jsonPath(sim + ".takesShortStays").value(hasItem(true)))
                .andExpect(jsonPath(sim + ".alreadyContacted").value(hasItem(false)));

        // Urgent messages: sent through the normal enquiry rules; each result is reported separately.
        String body = urgent(student, List.of(similar, 99_999_999L), "Urgent: I need a double room from Monday. Is a bed free?")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].sent").value(true))
                .andExpect(jsonPath("$[1].sent").value(false))
                .andExpect(jsonPath("$[1].error").value("Listing not found."))
                .andReturn().getResponse().getContentAsString();
        long thread = ((Number) JsonPath.read(body, "$[0].enquiryId")).longValue();
        mockMvc.perform(get("/api/v1/enquiries/" + thread).session(owner)).andExpect(jsonPath("$.messages", hasSize(1)));
        mockMvc.perform(get(R + "/alternatives?failedListingId=" + wanted).session(student))
                .andExpect(jsonPath(sim + ".alreadyContacted").value(hasItem(true)));
    }

    @Test
    void hiddenListingsStayPrivateAndInputIsChecked() throws Exception {
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        MockHttpSession admin = createAdminAndLogin();
        MockHttpSession student = readyStudent();
        long hidden = publishedWithToken(owner, admin, token(), l -> { });
        adminAction(admin, hidden, "suspend", "Fake").andExpect(status().isOk());

        // A suspended listing the student never saved or asked about is not revealed.
        mockMvc.perform(get(R + "/alternatives?failedListingId=" + hidden).session(student)).andExpect(status().isNotFound());
        mockMvc.perform(post(R + "/alerts/" + hidden + "/dismiss").with(csrf()).session(student)).andExpect(status().isNotFound());

        urgent(student, List.of(1L, 2L, 3L, 4L, 5L, 6L), "Need a bed").andExpect(status().isBadRequest());
        urgent(student, List.of(hidden), "you bastard, answer").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INAPPROPRIATE_LANGUAGE"));

        // Preferences are needed for alternatives; owners cannot use recovery.
        MockHttpSession fresh = registerAndLogin(Role.STUDENT);
        mockMvc.perform(put("/api/v1/student/profile").with(csrf()).session(fresh).contentType(MediaType.APPLICATION_JSON)
                .content("{\"collegeId\":1}")).andExpect(status().isOk());
        mockMvc.perform(get(R + "/alternatives").session(fresh)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("PREFERENCES_REQUIRED"));
        mockMvc.perform(get(R + "/alerts").session(owner)).andExpect(status().isForbidden());
    }
}
