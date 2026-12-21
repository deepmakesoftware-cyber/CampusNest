package com.campusnest.listing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;

import com.campusnest.auth.Role;
import com.campusnest.mail.OutboxEmailRepository;
import com.campusnest.support.ListingTestSupport;

/** B7: staff prepare a listing for an owner; only the owner can submit it. */
class AssistedListingApiTest extends ListingTestSupport {

    private static final String ASSISTED = "/api/v1/admin/assisted-listings";

    @Autowired
    private OutboxEmailRepository outbox;

    private String createJson(String email, boolean agreed) {
        return """
                {"ownerName":"Sunita Rao","ownerEmail":"%s","ownerPhone":"+91 98200 11111",
                 "title":"Rao Family PG, Matunga","consentNote":"Agreed by phone on 21 Dec","ownerAgreed":%s}
                """.formatted(email, agreed);
    }

    private long create(MockHttpSession admin, String email) throws Exception {
        String body = mockMvc.perform(post(ASSISTED).with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(createJson(email, true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    @Test
    void staffPrepareTheDraftAndANewOwnerSetsTheirOwnPasswordAndSubmits() throws Exception {
        MockHttpSession admin = createAdminAndLogin();
        String email = uniqueEmail();
        long id = create(admin, email);

        // The new owner account exists, but nobody knows its password.
        var owner = users.findByEmail(email).orElseThrow();
        assertThat(owner.getRole()).isEqualTo(Role.OWNER);
        assertThat(owner.getPhone()).isEqualTo("+91 98200 11111");

        // Staff fill in the whole listing and add a photo, through the same rules as the owner's editor.
        mockMvc.perform(put(ASSISTED + "/" + id).with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(completeListing())))
                .andExpect(status().isOk());
        mockMvc.perform(multipart(ASSISTED + "/" + id + "/images")
                        .file(new MockMultipartFile("file", "room.png", "image/png", pngBytes())).with(csrf()).session(admin))
                .andExpect(status().isOk());
        // There is no submit for staff.
        mockMvc.perform(post(ASSISTED + "/" + id + "/submit").with(csrf()).session(admin))
                .andExpect(status().is4xxClientError());

        // The owner's email has a set-password link and the listing link.
        String mail = outbox.findByToAddressOrderByCreatedAtDesc(email).get(0).getBody();
        assertThat(mail).contains("/owner/listings/" + id);
        Matcher token = Pattern.compile("token=([A-Za-z0-9_-]{43})").matcher(mail);
        assertThat(token.find()).isTrue();
        mockMvc.perform(post("/api/v1/auth/password-reset/confirm").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token.group(1) + "\",\"newPassword\":\"owner-own-pass-1\"}"))
                .andExpect(status().isNoContent());

        MockHttpSession ownerSession = login(email, "owner-own-pass-1");
        mockMvc.perform(get(OWNER_LISTINGS + "/" + id).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preparedByCampusNestAt").isNotEmpty());
        mockMvc.perform(post(OWNER_LISTINGS + "/" + id + "/submit").with(csrf()).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"));

        // Once submitted, the owner is in charge: staff can no longer change it.
        mockMvc.perform(put(ASSISTED + "/" + id).with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(completeListing())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("OWNER_IN_CHARGE"));
        mockMvc.perform(get(ASSISTED).session(admin))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].staffCanEdit").value(false));
    }

    @Test
    void anExistingOwnerKeepsTheirAccountAndPasswordAndOtherListingsAreOffLimits() throws Exception {
        MockHttpSession admin = createAdminAndLogin();
        String email = uniqueEmail();
        register(email, Role.OWNER);
        long ownDraft = createDraft(login(email, PASSWORD));
        long id = create(admin, email);

        assertThat(attemptLogin(email, PASSWORD).getResponse().getStatus()).isEqualTo(200);
        assertThat(outbox.findByToAddressOrderByCreatedAtDesc(email).get(0).getBody()).doesNotContain("token=");
        // Staff can only open listings they prepared, never the owner's own.
        mockMvc.perform(get(ASSISTED + "/" + ownDraft).session(admin)).andExpect(status().isNotFound());
        mockMvc.perform(get(ASSISTED + "/" + id).session(admin)).andExpect(status().isOk());
    }

    @Test
    void consentIsRequiredStudentsCannotBeOwnersAndOnlyAdminsMayDoThis() throws Exception {
        MockHttpSession admin = createAdminAndLogin();
        mockMvc.perform(post(ASSISTED).with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(createJson(uniqueEmail(), false)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.ownerAgreed").exists());

        String student = uniqueEmail();
        register(student, Role.STUDENT);
        mockMvc.perform(post(ASSISTED).with(csrf()).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(createJson(student, true)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_AN_OWNER"));

        MockHttpSession owner = registerAndLogin(Role.OWNER);
        mockMvc.perform(get(ASSISTED).session(owner)).andExpect(status().isForbidden());
    }
}
