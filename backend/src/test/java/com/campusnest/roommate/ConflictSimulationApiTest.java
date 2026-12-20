package com.campusnest.roommate;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import com.campusnest.auth.Role;
import com.campusnest.support.ApiTestSupport;
import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.ObjectMapper;

/** B20: a week can be simulated only with students whose habits the viewer can already see. */
class ConflictSimulationApiTest extends ApiTestSupport {

    private static final String ROOMMATES = "/api/v1/student/roommates";
    private static final ObjectMapper JSON = new ObjectMapper();

    private record Student(MockHttpSession session, long id) {
    }

    private Student student(String name, String gender, Map<String, Object> profile) throws Exception {
        String email = uniqueEmail();
        register(email, Role.STUDENT);
        MockHttpSession s = login(email, PASSWORD);
        mockMvc.perform(put("/api/v1/users/me").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\":\"" + name + "\"}")).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/student/profile").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                .content("{\"collegeId\":1,\"course\":\"MCA\",\"yearOfStudy\":1,\"gender\":\"" + gender + "\"}")).andExpect(status().isOk());
        if (profile != null) {
            mockMvc.perform(put(ROOMMATES + "/profile").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(profile))).andExpect(status().isOk());
        }
        return new Student(s, users.findByEmail(email).orElseThrow().getId());
    }

    private static Map<String, Object> profile(String sleep) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("discoverable", true);
        p.put("budgetMin", 8000);
        p.put("budgetMax", 11000);
        p.put("preferredLocalities", List.of("Matunga"));
        p.put("anywhereNearCollege", false);
        p.put("sleepSchedule", sleep);
        p.put("smoking", "NON_SMOKER");
        p.put("cannotLiveWithSmoker", false);
        p.put("studyEnvironment", "QUIET");
        p.put("cleanliness", 4);
        p.put("guests", 2);
        p.put("foodPreference", "VEG");
        p.put("sharingSize", "EITHER");
        p.put("sameGenderOnly", false);
        return p;
    }

    private String simulate(Student viewer, Student other, String query) {
        return ROOMMATES + "/simulate/" + other.id() + (query == null ? "" : "?" + query);
    }

    @Test
    void aMatchCanBeSimulatedAndWhatIfChangesOnlyThisRun() throws Exception {
        Student asha = student("Asha Kulkarni", "FEMALE", profile("EARLY"));
        Student meera = student("Meera Joshi", "FEMALE", profile("REGULAR"));

        mockMvc.perform(get(simulate(asha, meera, null)).session(asha.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.other.shortName").value("Meera J."))
                .andExpect(jsonPath("$.whatIfApplied").value(false))
                .andExpect(jsonPath("$.simulation.nameA").value("Asha K."))
                .andExpect(jsonPath("$.simulation.week.length()").value(168))
                .andExpect(jsonPath("$.simulation.categories.length()").value(7))
                .andExpect(jsonPath("$.simulation.categories[?(@.category == 'SLEEP')].total").value(21));

        // "What if I went to bed at the regular time?": no more sleep clash, but now a shared bathroom rush.
        mockMvc.perform(get(simulate(asha, meera, "sleep=REGULAR")).session(asha.session()))
                .andExpect(jsonPath("$.whatIfApplied").value(true))
                .andExpect(jsonPath("$.simulation.categories[?(@.category == 'SLEEP')].risk").value("NONE"))
                .andExpect(jsonPath("$.simulation.categories[?(@.category == 'MORNING')].total").value(5));
        mockMvc.perform(get(ROOMMATES + "/profile").session(asha.session())).andExpect(jsonPath("$.sleepSchedule").value("EARLY"));

        mockMvc.perform(get(simulate(asha, meera, "guests=9")).session(asha.session()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("INVALID_WHAT_IF"));
        mockMvc.perform(get(simulate(asha, meera, "sleep=NEVER")).session(asha.session())).andExpect(status().isBadRequest());
        mockMvc.perform(get(simulate(asha, asha, null)).session(asha.session())).andExpect(status().isBadRequest());
    }

    @Test
    void strangersBlockedStudentsAndMissingProfilesAreRefused() throws Exception {
        Map<String, Object> sameGender = profile("EARLY");
        sameGender.put("sameGenderOnly", true);
        Student asha = student("Asha Kulkarni", "FEMALE", sameGender);
        Student rohan = student("Rohan Mehta", "MALE", profile("LATE"));
        Student meera = student("Meera Joshi", "FEMALE", profile("EARLY"));
        Student noProfile = student("Isha Patil", "FEMALE", null);

        // Not a match (Asha wants a same-gender roommate) and not connected.
        mockMvc.perform(get(simulate(rohan, asha, null)).session(rohan.session()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("STUDENT_NOT_FOUND"));

        mockMvc.perform(post(ROOMMATES + "/blocks/" + meera.id()).with(csrf()).session(asha.session())).andExpect(status().isNoContent());
        mockMvc.perform(get(simulate(meera, asha, null)).session(meera.session())).andExpect(status().isNotFound());

        mockMvc.perform(get(simulate(noProfile, meera, null)).session(noProfile.session()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("ROOMMATE_PROFILE_REQUIRED"));
    }

    @Test
    void connectionsStaySimulatableAfterHidingFromMatches() throws Exception {
        Student asha = student("Asha Kulkarni", "FEMALE", profile("EARLY"));
        Student meera = student("Meera Joshi", "FEMALE", profile("LATE"));
        String sent = mockMvc.perform(post(ROOMMATES + "/requests").with(csrf()).session(asha.session())
                .contentType(MediaType.APPLICATION_JSON).content("{\"toUserId\":" + meera.id() + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(sent, "$.id")).longValue();
        mockMvc.perform(post(ROOMMATES + "/requests/" + id + "/accept").with(csrf()).session(meera.session())).andExpect(status().isOk());

        Map<String, Object> hidden = profile("LATE");
        hidden.put("discoverable", false);
        mockMvc.perform(put(ROOMMATES + "/profile").with(csrf()).session(meera.session()).contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(hidden))).andExpect(status().isOk());

        mockMvc.perform(get(simulate(asha, meera, null)).session(asha.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulation.categories[0].category").value("SLEEP"))
                .andExpect(jsonPath("$.simulation.categories[0].risk").value("HIGH"));

        MockHttpSession owner = registerAndLogin(Role.OWNER);
        mockMvc.perform(get(ROOMMATES + "/simulate/" + meera.id()).session(owner)).andExpect(status().isForbidden());
    }
}
