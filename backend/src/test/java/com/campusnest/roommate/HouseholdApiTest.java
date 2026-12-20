package com.campusnest.roommate;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.test.web.servlet.ResultActions;

import com.campusnest.auth.Role;
import com.campusnest.support.ApiTestSupport;
import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.ObjectMapper;

/** B17 acceptance tests: households, invitations from connections, and join requests every member must approve. */
class HouseholdApiTest extends ApiTestSupport {

    private static final String BASE = "/api/v1/student/households";
    private static final String ROOMMATES = "/api/v1/student/roommates";
    private static final ObjectMapper JSON = new ObjectMapper();

    private record Student(MockHttpSession session, long id, String email) {
    }

    private Student student(String name, String gender, Map<String, Object> profile) throws Exception {
        String email = uniqueEmail();
        register(email, Role.STUDENT);
        MockHttpSession s = login(email, PASSWORD);
        mockMvc.perform(put("/api/v1/users/me").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\":\"" + name + "\",\"phone\":\"+91 98111 22233\"}")).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/student/profile").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                .content("{\"collegeId\":1,\"course\":\"MCA\",\"yearOfStudy\":1,\"gender\":\"" + gender + "\"}")).andExpect(status().isOk());
        if (profile != null) {
            mockMvc.perform(put(ROOMMATES + "/profile").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(profile))).andExpect(status().isOk());
        }
        return new Student(s, users.findByEmail(email).orElseThrow().getId(), email);
    }

    private static Map<String, Object> profile() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("discoverable", true);
        p.put("budgetMin", 8000);
        p.put("budgetMax", 11000);
        p.put("preferredLocalities", List.of("Matunga", "Dadar"));
        p.put("anywhereNearCollege", false);
        p.put("sleepSchedule", "EARLY");
        p.put("smoking", "NON_SMOKER");
        p.put("cannotLiveWithSmoker", false);
        p.put("studyEnvironment", "QUIET");
        p.put("cleanliness", 4);
        p.put("guests", 2);
        p.put("foodPreference", "VEG");
        p.put("sharingSize", "EITHER");
        p.put("sameGenderOnly", false);
        p.put("about", "MCA first year.");
        return p;
    }

    private static String household(String name, int openSpots, Integer rent) {
        return "{\"name\":\"" + name + "\",\"locality\":\"Matunga\",\"rentPerPerson\":" + rent + ",\"openSpots\":" + openSpots
                + ",\"about\":\"2BHK near the station, quiet flat.\"}";
    }

    private long createHousehold(Student s, String name, int openSpots) throws Exception {
        String body = mockMvc.perform(post(BASE).with(csrf()).session(s.session()).contentType(MediaType.APPLICATION_JSON)
                .content(household(name, openSpots, 9000))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void connect(Student a, Student b) throws Exception {
        String sent = mockMvc.perform(post(ROOMMATES + "/requests").with(csrf()).session(a.session())
                .contentType(MediaType.APPLICATION_JSON).content("{\"toUserId\":" + b.id() + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(sent, "$.id")).longValue();
        mockMvc.perform(post(ROOMMATES + "/requests/" + id + "/accept").with(csrf()).session(b.session())).andExpect(status().isOk());
    }

    private ResultActions invite(Student from, Student to) throws Exception {
        return mockMvc.perform(post(BASE + "/mine/invites").with(csrf()).session(from.session())
                .contentType(MediaType.APPLICATION_JSON).content("{\"studentId\":" + to.id() + ",\"message\":\"Join our flat?\"}"));
    }

    private ResultActions askToJoin(Student s, long householdId) throws Exception {
        return mockMvc.perform(post(BASE + "/" + householdId + "/join").with(csrf()).session(s.session())
                .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"Hi, I am looking near Matunga.\"}"));
    }

    private ResultActions vote(Student member, long requestId, boolean approve) throws Exception {
        return mockMvc.perform(post(BASE + "/mine/requests/" + requestId + "/vote").with(csrf()).session(member.session())
                .contentType(MediaType.APPLICATION_JSON).content("{\"approve\":" + approve + "}"));
    }

    private Map<String, Object> matchFor(Student viewer, long householdId) throws Exception {
        String body = mockMvc.perform(get(BASE + "/matches").session(viewer.session()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> found = JsonPath.read(body, "$[?(@.household.id == " + householdId + ")]");
        return found.isEmpty() ? null : found.get(0);
    }

    @Test
    void connectionsAreInvitedAndStrangersJoinOnlyWhenEveryMemberAgrees() throws Exception {
        Student asha = student("Asha Kulkarni", "FEMALE", profile());
        Student priya = student("Priya Nair", "FEMALE", profile());
        Student kavya = student("Kavya Rao", "FEMALE", profile());
        long id = createHousehold(asha, "Matunga flat", 2);

        // Only connections can be invited.
        invite(asha, priya).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("NOT_CONNECTED"));
        connect(asha, priya);
        mockMvc.perform(get(BASE + "/mine").session(asha.session()))
                .andExpect(jsonPath("$.invitable[?(@.userId == " + priya.id() + ")]").isNotEmpty());
        invite(asha, priya).andExpect(status().isCreated()).andExpect(jsonPath("$.invites[0].inviteeName").value("Priya Nair"));
        invite(asha, priya).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("REQUEST_EXISTS"));

        String invites = mockMvc.perform(get(BASE + "/invites").session(priya.session()))
                .andExpect(jsonPath("$[0].household.name").value("Matunga flat"))
                .andExpect(jsonPath("$[0].invitedByName").value("Asha K."))
                .andExpect(jsonPath("$[0].fit.percent").value(100))
                .andReturn().getResponse().getContentAsString();
        long inviteId = ((Number) JsonPath.read(invites, "$[0].id")).longValue();
        mockMvc.perform(post(BASE + "/invites/" + inviteId + "/accept").with(csrf()).session(asha.session()))
                .andExpect(status().isConflict()); // only the invitee answers
        mockMvc.perform(post(BASE + "/invites/" + inviteId + "/accept").with(csrf()).session(priya.session()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(BASE + "/mine").session(priya.session()))
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.openSpots").value(1))
                .andExpect(jsonPath("$.members[0].email").value(asha.email()));

        // A stranger sees a privacy-limited preview and a score against every member.
        Map<String, Object> match = matchFor(kavya, id);
        assertThat(match).isNotNull();
        String json = JSON.writeValueAsString(match);
        assertThat(JsonPath.<Integer>read(json, "$.fit.percent")).isEqualTo(100);
        assertThat(JsonPath.<List<?>>read(json, "$.fit.members")).hasSize(2);
        assertThat(json).doesNotContain("Kulkarni").doesNotContain(asha.email()).doesNotContain("98111");

        String asked = askToJoin(kavya, id).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.membersNeeded").value(2))
                .andReturn().getResponse().getContentAsString();
        long requestId = ((Number) JsonPath.read(asked, "$.id")).longValue();
        askToJoin(kavya, id).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("REQUEST_EXISTS"));
        assertThat(matchFor(kavya, id).get("myRequestStatus")).isEqualTo("PENDING");

        // One approval is not enough; every member must say yes.
        vote(asha, requestId, true).andExpect(status().isOk())
                .andExpect(jsonPath("$.joinRequests[0].myVote").value(true))
                .andExpect(jsonPath("$.joinRequests[0].applicant.shortName").value("Kavya R."));
        mockMvc.perform(get(BASE + "/my-requests").session(kavya.session()))
                .andExpect(jsonPath("$[0].status").value("PENDING")).andExpect(jsonPath("$[0].approvals").value(1));
        vote(kavya, requestId, true).andExpect(status().isNotFound()); // not a member
        vote(priya, requestId, true).andExpect(status().isOk()).andExpect(jsonPath("$.members.length()").value(3))
                .andExpect(jsonPath("$.openSpots").value(0)).andExpect(jsonPath("$.joinRequests.length()").value(0));

        mockMvc.perform(get(BASE + "/my-requests").session(kavya.session())).andExpect(jsonPath("$[0].status").value("ACCEPTED"));
        mockMvc.perform(get(BASE + "/mine").session(kavya.session())).andExpect(jsonPath("$.name").value("Matunga flat"));
        // Full now: no longer listed.
        Student neha = student("Neha Shah", "FEMALE", profile());
        assertThat(matchFor(neha, id)).isNull();
        askToJoin(neha, id).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("HOUSEHOLD_FULL"));

        // Leaving: the last one out dissolves the household.
        for (Student s : List.of(kavya, priya, asha)) {
            mockMvc.perform(post(BASE + "/mine/leave").with(csrf()).session(s.session())).andExpect(status().isNoContent());
            mockMvc.perform(get(BASE + "/mine").session(s.session())).andExpect(status().isNoContent());
        }
        mockMvc.perform(get(BASE + "/my-requests").session(kavya.session()))
                .andExpect(jsonPath("$[?(@.household.id == " + id + ")]").isEmpty());
    }

    @Test
    void oneNoDeclinesAndTheStudentWaitsBeforeAskingAgain() throws Exception {
        Student asha = student("Asha Kulkarni", "FEMALE", profile());
        Student kavya = student("Kavya Rao", "FEMALE", profile());
        long id = createHousehold(asha, "Dadar room", 1);
        long requestId = ((Number) JsonPath.read(askToJoin(kavya, id).andReturn().getResponse().getContentAsString(), "$.id")).longValue();
        vote(asha, requestId, false).andExpect(status().isOk()).andExpect(jsonPath("$.members.length()").value(1));
        mockMvc.perform(get(BASE + "/my-requests").session(kavya.session())).andExpect(jsonPath("$[0].status").value("DECLINED"));
        askToJoin(kavya, id).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("RECENTLY_DECLINED"));
        vote(asha, requestId, true).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("REQUEST_CLOSED"));
    }

    @Test
    void dealbreakersBlocksAndMissingProfilesKeepHouseholdsApart() throws Exception {
        Map<String, Object> sameGender = profile();
        sameGender.put("sameGenderOnly", true);
        Student asha = student("Asha Kulkarni", "FEMALE", sameGender);
        Student rohan = student("Rohan Mehta", "MALE", profile());
        Student meera = student("Meera Joshi", "FEMALE", profile());
        Student noProfile = student("Isha Patil", "FEMALE", null);
        long id = createHousehold(asha, "Girls only flat", 2);

        assertThat(matchFor(rohan, id)).isNull();
        askToJoin(rohan, id).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("NOT_COMPATIBLE"));

        Map<String, Object> tight = profile();
        tight.put("budgetMin", 6000);
        tight.put("budgetMax", 8500);
        Student tightBudget = student("Sana Khan", "FEMALE", tight);
        assertThat(matchFor(tightBudget, id)).isNull(); // ₹9,000 per person is above ₹8,500

        mockMvc.perform(post(ROOMMATES + "/blocks/" + meera.id()).with(csrf()).session(asha.session())).andExpect(status().isNoContent());
        assertThat(matchFor(meera, id)).isNull();
        askToJoin(meera, id).andExpect(status().isNotFound());

        mockMvc.perform(get(BASE + "/matches").session(noProfile.session()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("ROOMMATE_PROFILE_REQUIRED"));
        mockMvc.perform(post(BASE).with(csrf()).session(noProfile.session()).contentType(MediaType.APPLICATION_JSON)
                .content(household("My flat", 1, null))).andExpect(status().isConflict());

        // One household per student; bad input and foul language are rejected.
        mockMvc.perform(post(BASE).with(csrf()).session(asha.session()).contentType(MediaType.APPLICATION_JSON)
                .content(household("Second flat", 1, 9000))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_IN_HOUSEHOLD"));
        mockMvc.perform(put(BASE + "/mine").with(csrf()).session(asha.session()).contentType(MediaType.APPLICATION_JSON)
                .content(household("Girls only flat", 9, 9000))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.openSpots").exists());
        mockMvc.perform(put(BASE + "/mine").with(csrf()).session(asha.session()).contentType(MediaType.APPLICATION_JSON)
                .content(household("Fuck this flat", 1, 9000))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INAPPROPRIATE_LANGUAGE"));

        MockHttpSession owner = registerAndLogin(Role.OWNER);
        mockMvc.perform(get(BASE + "/matches").session(owner)).andExpect(status().isForbidden());
    }
}
