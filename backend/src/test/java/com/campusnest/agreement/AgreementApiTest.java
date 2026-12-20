package com.campusnest.agreement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

/** B18 acceptance tests: agreements for connections and households, edited together with revision checks. */
class AgreementApiTest extends ApiTestSupport {

    private static final String BASE = "/api/v1/student/agreements";
    private static final String ROOMMATES = "/api/v1/student/roommates";
    private static final ObjectMapper JSON = new ObjectMapper();

    private record Student(MockHttpSession session, long id) {
    }

    private Student student(String name, String sleep, String food) throws Exception {
        String email = uniqueEmail();
        register(email, Role.STUDENT);
        MockHttpSession s = login(email, PASSWORD);
        mockMvc.perform(put("/api/v1/users/me").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\":\"" + name + "\"}")).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/student/profile").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                .content("{\"collegeId\":1,\"course\":\"MCA\",\"yearOfStudy\":1,\"gender\":\"FEMALE\"}")).andExpect(status().isOk());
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
        p.put("foodPreference", food);
        p.put("sharingSize", "EITHER");
        p.put("sameGenderOnly", false);
        mockMvc.perform(put(ROOMMATES + "/profile").with(csrf()).session(s).contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(p))).andExpect(status().isOk());
        return new Student(s, users.findByEmail(email).orElseThrow().getId());
    }

    private void connect(Student a, Student b) throws Exception {
        String sent = mockMvc.perform(post(ROOMMATES + "/requests").with(csrf()).session(a.session())
                .contentType(MediaType.APPLICATION_JSON).content("{\"toUserId\":" + b.id() + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(sent, "$.id")).longValue();
        mockMvc.perform(post(ROOMMATES + "/requests/" + id + "/accept").with(csrf()).session(b.session())).andExpect(status().isOk());
    }

    private ResultActions create(Student s, String json) throws Exception {
        return mockMvc.perform(post(BASE).with(csrf()).session(s.session()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long num(String json, String path) {
        return ((Number) JsonPath.read(json, path)).longValue();
    }

    private ResultActions editClause(Student s, long id, long clauseId, long revision, String title, String text, Boolean discuss) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("revision", revision);
        body.put("title", title);
        body.put("text", text);
        body.put("needsDiscussion", discuss);
        return mockMvc.perform(put(BASE + "/" + id + "/clauses/" + clauseId).with(csrf()).session(s.session())
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body)));
    }

    @Test
    void connectionsBuildAndEditAnAgreementTogether() throws Exception {
        Student asha = student("Asha Kulkarni", "EARLY", "VEG");
        Student priya = student("Priya Nair", "LATE", "NON_VEG");
        Student outsider = student("Neha Shah", "EARLY", "VEG");

        create(asha, "{\"withUserId\":" + priya.id() + "}").andExpect(status().isNotFound()); // not connected yet
        connect(asha, priya);

        String made = create(asha, "{\"withUserId\":" + priya.id() + "}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Roommate agreement: Asha K. and Priya N."))
                .andExpect(jsonPath("$.parties.length()").value(2))
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.clauses[?(@.category == 'QUIET_HOURS')].needsDiscussion").value(true))
                .andReturn().getResponse().getContentAsString();
        long id = num(made, "$.id");
        int discussAtStart = JsonPath.read(made, "$.toDiscuss");
        assertThat(discussAtStart).isGreaterThanOrEqualTo(3);
        // The same pair, from either side, gets the same agreement.
        create(priya, "{\"withUserId\":" + asha.id() + "}").andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));

        assertThat(JsonPath.<String>read(made, "$.clauses[1].category")).isEqualTo("QUIET_HOURS");
        long quietId = num(made, "$.clauses[1].id");
        // Priya agrees the quiet hours (resolving the discussion) with a small change.
        editClause(priya, id, quietId, 1, "Quiet hours", "Quiet hours are 23:00 to 08:00, headphones after that.", false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.toDiscuss").value(discussAtStart - 1))
                .andExpect(jsonPath("$.clauses[1].edited").value(true))
                .andExpect(jsonPath("$.updatedByName").value("Priya Nair"));
        // Asha's edit was based on revision 1: refused, so Priya's change is not silently overwritten.
        editClause(asha, id, quietId, 1, "Quiet hours", "Quiet hours are 22:00 to 08:00.", true)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("STALE_REVISION"));

        // Custom clauses start as "discuss"; foul language is refused.
        mockMvc.perform(post(BASE + "/" + id + "/clauses").with(csrf()).session(asha.session()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"revision\":2,\"title\":\"Plants\",\"text\":\"Water the balcony plants on Sundays.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.revision").value(3))
                .andExpect(jsonPath("$.clauses[-1].category").value("CUSTOM"))
                .andExpect(jsonPath("$.clauses[-1].needsDiscussion").value(true));
        mockMvc.perform(post(BASE + "/" + id + "/clauses").with(csrf()).session(asha.session()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"revision\":3,\"title\":\"Rule\",\"text\":\"No bullshit in the kitchen.\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("INAPPROPRIATE_LANGUAGE"));

        // Rebuilding from profiles rewrites generated clauses but keeps the custom one.
        String rebuilt = mockMvc.perform(post(BASE + "/" + id + "/rebuild").with(csrf()).session(priya.session())
                .contentType(MediaType.APPLICATION_JSON).content("{\"revision\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(4))
                .andExpect(jsonPath("$.clauses[-1].title").value("Plants"))
                .andExpect(jsonPath("$.clauses[1].edited").value(false))
                .andReturn().getResponse().getContentAsString();
        long plantsId = num(rebuilt, "$.clauses[-1].id");
        int count = JsonPath.read(rebuilt, "$.clauses.length()");
        mockMvc.perform(delete(BASE + "/" + id + "/clauses/" + plantsId).with(csrf()).session(asha.session()).param("revision", "4"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.clauses.length()").value(count - 1));

        // Outsiders see nothing.
        mockMvc.perform(get(BASE + "/" + id).session(outsider.session())).andExpect(status().isNotFound());
        mockMvc.perform(get(BASE).session(priya.session())).andExpect(jsonPath("$[?(@.id == " + id + ")].partyNames[0]").value("Asha Kulkarni"));

        mockMvc.perform(delete(BASE + "/" + id).with(csrf()).session(priya.session()).param("revision", "5")).andExpect(status().isNoContent());
        mockMvc.perform(get(BASE + "/" + id).session(asha.session())).andExpect(status().isNotFound());
    }

    @Test
    void aHouseholdAgreementCoversEveryMemberAndUsesTheRent() throws Exception {
        Student asha = student("Asha Kulkarni", "EARLY", "VEG");
        Student meera = student("Meera Joshi", "EARLY", "VEG");
        String h = mockMvc.perform(post("/api/v1/student/households").with(csrf()).session(asha.session())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Matunga flat\",\"locality\":\"Matunga\",\"rentPerPerson\":9000,\"openSpots\":1}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long householdId = num(h, "$.id");

        create(asha, "{\"householdId\":" + householdId + "}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("HOUSEHOLD_TOO_SMALL"));
        create(meera, "{\"householdId\":" + householdId + "}").andExpect(status().isNotFound()); // not a member

        connect(asha, meera);
        mockMvc.perform(post("/api/v1/student/households/mine/invites").with(csrf()).session(asha.session())
                .contentType(MediaType.APPLICATION_JSON).content("{\"studentId\":" + meera.id() + "}")).andExpect(status().isCreated());
        String invites = mockMvc.perform(get("/api/v1/student/households/invites").session(meera.session()))
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(post("/api/v1/student/households/invites/" + num(invites, "$[0].id") + "/accept").with(csrf())
                .session(meera.session())).andExpect(status().isNoContent());

        create(meera, "{\"householdId\":" + householdId + "}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Matunga flat: house agreement"))
                .andExpect(jsonPath("$.household.id").value(householdId))
                .andExpect(jsonPath("$.parties.length()").value(2))
                .andExpect(jsonPath("$.membersChanged").value(false))
                .andExpect(jsonPath("$.clauses[0].text").value(org.hamcrest.Matchers.startsWith("Rent is ₹9,000 per person per month")))
                // Both sleep early: quiet hours are settled, and both need the bathroom at 06:00.
                .andExpect(jsonPath("$.clauses[1].needsDiscussion").value(false))
                .andExpect(jsonPath("$.clauses[?(@.category == 'MORNING')]").isNotEmpty());

        create(asha, "{}").andExpect(status().isBadRequest());
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        mockMvc.perform(get(BASE).session(owner)).andExpect(status().isForbidden());
    }

    private ResultActions sign(Student s, long id, long revision, String name, boolean consent, String hash) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("revision", revision);
        body.put("typedName", name);
        body.put("consent", consent);
        body.put("textHash", hash);
        return mockMvc.perform(post(BASE + "/" + id + "/sign").with(csrf()).session(s.session())
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body)));
    }

    @Test
    void everyoneSignsTheExactTextAndAnyEditClearsTheSignatures() throws Exception {
        Student asha = student("Asha Kulkarni", "EARLY", "VEG");
        Student meera = student("Meera Joshi", "EARLY", "VEG");
        connect(asha, meera);
        String made = create(asha, "{\"withUserId\":" + meera.id() + "}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.toDiscuss").value(1)) // only the rent split: no rent is known for a pair
                .andReturn().getResponse().getContentAsString();
        long id = num(made, "$.id");
        String hash1 = JsonPath.read(made, "$.textHash");
        assertThat(hash1).isEqualTo(AgreementText.sha256(JsonPath.read(made, "$.canonicalText")));

        sign(asha, id, 1, "Asha Kulkarni", true, hash1)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("STILL_TO_DISCUSS"));
        long rentId = num(made, "$.clauses[0].id");
        String agreed = editClause(meera, id, rentId, 1, "Rent and bills", JsonPath.read(made, "$.clauses[0].text"), false)
                .andExpect(jsonPath("$.toDiscuss").value(0)).andReturn().getResponse().getContentAsString();
        String hash = JsonPath.read(agreed, "$.textHash");
        assertThat(hash).isNotEqualTo(hash1); // a new version is a new text

        sign(asha, id, 2, "Asha K", true, hash).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("NAME_MISMATCH")).andExpect(jsonPath("$.fields.typedName").exists());
        sign(asha, id, 2, "Asha Kulkarni", false, hash).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("CONSENT_REQUIRED"));
        sign(asha, id, 2, "Asha Kulkarni", true, hash1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("TEXT_CHANGED"));
        sign(asha, id, 1, "Asha Kulkarni", true, hash).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("STALE_REVISION"));

        sign(asha, id, 2, "  asha kulkarni ", true, hash).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SIGNING"))
                .andExpect(jsonPath("$.revision").value(2)) // signing is not an edit
                .andExpect(jsonPath("$.signedByMe").value(true))
                .andExpect(jsonPath("$.signatures[0].typedName").value("asha kulkarni"))
                .andExpect(jsonPath("$.signatures[0].textHash").value(hash));
        sign(asha, id, 2, "Asha Kulkarni", true, hash).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_SIGNED"));
        sign(meera, id, 2, "Meera Joshi", true, hash).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SIGNED"))
                .andExpect(jsonPath("$.parties[?(@.signed == false)]").isEmpty());
        mockMvc.perform(get(BASE).session(asha.session())).andExpect(jsonPath("$[?(@.id == " + id + ")].status").value("SIGNED"));

        // Any change, even marking a clause to discuss again, clears every signature.
        editClause(meera, id, rentId, 2, "Rent and bills", JsonPath.read(made, "$.clauses[0].text"), true)
                .andExpect(jsonPath("$.revision").value(3))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.signatures.length()").value(0))
                .andExpect(jsonPath("$.signaturesClearedByName").value("Meera Joshi"));
        mockMvc.perform(post(BASE + "/" + id + "/withdraw-signature").with(csrf()).session(asha.session()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("NOT_SIGNED"));
    }
}
