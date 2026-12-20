package com.campusnest.geocoding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import com.campusnest.auth.Role;
import com.campusnest.support.ApiTestSupport;
import com.campusnest.support.FakeGeocoder;

/** B8: address search and reverse lookup through the API, with the fake geocoder. */
class GeocodingApiTest extends ApiTestSupport {

    @Autowired
    private FakeGeocoder geocoder;

    @Test
    void searchFindsPlacesAndRepeatsComeFromTheCache() throws Exception {
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        String q = "Bhau Daji Road " + System.nanoTime();
        int before = geocoder.calls.get();
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/api/v1/geo/search").param("q", q).session(owner))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].locality").value("Matunga East"))
                    .andExpect(jsonPath("$[0].pincode").value("400019"));
        }
        assertThat(geocoder.calls.get() - before).isEqualTo(1);
    }

    @Test
    void reverseLookupFillsTheAddressOrSaysNothingFound() throws Exception {
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        mockMvc.perform(get("/api/v1/geo/reverse").param("lat", "19.04").param("lng", "72.84").session(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locality").value("Mahim West"));
        mockMvc.perform(get("/api/v1/geo/reverse").param("lat", "0").param("lng", "0").session(owner))
                .andExpect(status().isNoContent());
    }

    @Test
    void badQueriesNoInternetAndNoLoginGetClearAnswers() throws Exception {
        MockHttpSession student = registerAndLogin(Role.STUDENT);
        mockMvc.perform(get("/api/v1/geo/search").param("q", "ab").session(student))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.q").exists());
        mockMvc.perform(get("/api/v1/geo/search").param("q", "offline " + System.nanoTime()).session(student))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("GEOCODING_UNAVAILABLE"));
        mockMvc.perform(get("/api/v1/geo/search").param("q", "Dadar station"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void eachPersonHasASearchLimit() throws Exception {
        MockHttpSession owner = registerAndLogin(Role.OWNER);
        String run = String.valueOf(System.nanoTime());
        for (int i = 0; i < GeocodingService.PER_USER_LIMIT; i++) {
            mockMvc.perform(get("/api/v1/geo/search").param("q", "street " + run + " " + i).session(owner))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/v1/geo/search").param("q", "street " + run + " one more").session(owner))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").value("TOO_MANY_SEARCHES"));
    }
}
