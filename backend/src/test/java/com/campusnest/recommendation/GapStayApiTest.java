package com.campusnest.recommendation;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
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

/** B15: a student waiting for a room that frees up later sees declared short stays for the nights in between. */
class GapStayApiTest extends ListingTestSupport {

    private MockHttpSession studentWithCollege() throws Exception {
        MockHttpSession student = registerAndLogin(Role.STUDENT);
        mockMvc.perform(put("/api/v1/student/profile").with(csrf()).session(student).contentType(MediaType.APPLICATION_JSON)
                .content("{\"collegeId\":1}")).andExpect(status().isOk());
        return student;
    }

    private long roomId(MockHttpSession owner, long listingId) throws Exception {
        String body = mockMvc.perform(get(OWNER_LISTINGS + "/" + listingId).session(owner)).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.rooms[0].id")).longValue();
    }

    private ResultActions availability(MockHttpSession owner, long listingId, long roomId, int beds, LocalDate nextFree) throws Exception {
        Map<String, Object> room = new java.util.HashMap<>(Map.of("roomId", roomId, "bedsAvailable", beds));
        if (nextFree != null) {
            room.put("nextFreeOn", nextFree.toString());
        }
        return mockMvc.perform(patch(OWNER_LISTINGS + "/" + listingId + "/availability").with(csrf()).session(owner)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("rooms", List.of(room)))));
    }

    @Test
    void plansTheNightsUntilTheChosenRoomIsFree() throws Exception {
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        MockHttpSession admin = createAdminAndLogin();
        MockHttpSession student = studentWithCollege();
        LocalDate today = Dates.today();

        // The place the student wants: full now, next bed free in 15 days.
        long wanted = publishedWithToken(owner, admin, token(), l -> { });
        availability(owner, wanted, roomId(owner, wanted), 0, today.plusDays(15))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms[0].nextFreeOn").value(today.plusDays(15).toString()));
        // Short stays: one that fits, one that needs at least 20 nights.
        long stay = publishedWithToken(owner, admin, token(), l -> {
            l.put("shortStayNightlyRate", 500);
            l.put("shortStayMinNights", 3);
        });
        long longOnly = publishedWithToken(owner, admin, token(), l -> {
            l.put("shortStayNightlyRate", 300);
            l.put("shortStayMinNights", 20);
        });

        // Students see both facts on the listing pages.
        mockMvc.perform(get("/api/v1/listings/" + wanted))
                .andExpect(jsonPath("$.rooms[0].bedsAvailable").value(0))
                .andExpect(jsonPath("$.rooms[0].nextFreeOn").value(today.plusDays(15).toString()));
        mockMvc.perform(get("/api/v1/listings/" + stay))
                .andExpect(jsonPath("$.shortStay.nightlyRate").value(500))
                .andExpect(jsonPath("$.shortStay.minNights").value(3));

        // Arriving today: 15 nights, the move-in date comes from the owner's "next free" date.
        String stayPath = "$.options[?(@.listingId == " + stay + ")]";
        mockMvc.perform(get("/api/v1/student/gap-stay?listingId=" + wanted).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nights").value(15))
                .andExpect(jsonPath("$.moveInOn").value(today.plusDays(15).toString()))
                .andExpect(jsonPath("$.noGapNeeded").value(false))
                .andExpect(jsonPath("$.target.listingId").value(wanted))
                .andExpect(jsonPath(stayPath + ".totalCost").value(hasItem(7500)))
                .andExpect(jsonPath(stayPath + ".kmToTarget").value(hasItem(0.0)))
                .andExpect(jsonPath("$.options[?(@.listingId == " + longOnly + ")]").isEmpty())
                .andExpect(jsonPath("$.excludedByReason['Needs a longer stay than your gap']").exists());

        // Arriving in 5 days: 10 nights.
        mockMvc.perform(get("/api/v1/student/gap-stay?listingId=" + wanted + "&arriveOn=" + today.plusDays(5)).session(student))
                .andExpect(jsonPath("$.nights").value(10))
                .andExpect(jsonPath(stayPath + ".totalCost").value(hasItem(5000)));

        // Without a target listing, the student gives both dates.
        mockMvc.perform(get("/api/v1/student/gap-stay?moveInOn=" + today.plusDays(4)).session(student))
                .andExpect(jsonPath("$.nights").value(4))
                .andExpect(jsonPath("$.target").doesNotExist())
                .andExpect(jsonPath(stayPath + ".totalCost").value(hasItem(2000)));

        // A room with a free bed needs no gap stay.
        mockMvc.perform(get("/api/v1/student/gap-stay?listingId=" + stay).session(student))
                .andExpect(jsonPath("$.noGapNeeded").value(true));
    }

    @Test
    void datesAreChecked() throws Exception {
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        MockHttpSession admin = createAdminAndLogin();
        MockHttpSession student = studentWithCollege();
        LocalDate today = Dates.today();
        long full = publishedWithToken(owner, admin, token(), l -> { });
        long room = roomId(owner, full);

        // Full but no date given by the owner, and none by the student.
        availability(owner, full, room, 0, null).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/student/gap-stay?listingId=" + full).session(student))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.moveInOn").exists());
        // Move-in before arrival; arrival in the past; more than 90 nights.
        mockMvc.perform(get("/api/v1/student/gap-stay?arriveOn=" + today.plusDays(5) + "&moveInOn=" + today.plusDays(2)).session(student))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.moveInOn").exists());
        mockMvc.perform(get("/api/v1/student/gap-stay?arriveOn=" + today.minusDays(1) + "&moveInOn=" + today.plusDays(2)).session(student))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.arriveOn").exists());
        mockMvc.perform(get("/api/v1/student/gap-stay?moveInOn=" + today.plusDays(120)).session(student))
                .andExpect(status().isBadRequest());

        // Owners: a past date is dropped, more than a year ahead is refused, a free bed clears the date.
        availability(owner, full, room, 0, today.minusDays(3)).andExpect(jsonPath("$.rooms[0].nextFreeOn").doesNotExist());
        availability(owner, full, room, 0, today.plusYears(2)).andExpect(status().isBadRequest());
        availability(owner, full, room, 1, today.plusDays(10)).andExpect(jsonPath("$.rooms[0].nextFreeOn").doesNotExist());

        // Short-stay values are validated.
        long draft = createDraft(owner);
        Map<String, Object> bad = completeListing();
        bad.put("shortStayNightlyRate", 50);
        putListing(owner, draft, bad).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.shortStayNightlyRate").exists());

        // Only students can plan.
        mockMvc.perform(get("/api/v1/student/gap-stay?moveInOn=" + today.plusDays(3)).session(owner)).andExpect(status().isForbidden());
    }
}
