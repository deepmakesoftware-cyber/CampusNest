package com.campusnest.commute;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import com.campusnest.auth.Role;
import com.campusnest.support.ApiTestSupport;

/** B9 with the real V17 network: real routes, nearest stations, and admin time changes. */
class RailNetworkApiTest extends ApiTestSupport {

    static final double VJTI_LAT = 19.022172;
    static final double VJTI_LNG = 72.856204;

    @Autowired
    private RailNetworkService rail;

    @Test
    void fromThaneToVjtiTakesTheCentralLineTowardsCsmt() {
        RailNetwork.Journey j = rail.network().route(19.1862, 72.9760, VJTI_LAT, VJTI_LNG).orElseThrow();
        assertThat(j.fromStation()).isEqualTo("Thane");
        assertThat(j.legs().get(0).lineName()).isEqualTo("Central line");
        assertThat(j.legs().get(0).towards()).isEqualTo("Mumbai CSMT");
        assertThat(j.railKm()).isBetween(18.0, 26.0);
        assertThat(j.totalMinutes()).isBetween(40, 75);
    }

    @Test
    void fromVashiToVjtiUsesTheHarbourLine() {
        RailNetwork.Journey j = rail.network().route(19.0634, 72.9990, VJTI_LAT, VJTI_LNG).orElseThrow();
        assertThat(j.fromStation()).isEqualTo("Vashi");
        assertThat(j.legs()).extracting(RailNetwork.Leg::lineName).contains("Harbour line");
    }

    @Test
    void fromVirarToVjtiChangesFromTheWesternLine() {
        // Western line south, then a change (Mahim to the Harbour line for King's Circle, or Dadar to the Central line).
        RailNetwork.Journey j = rail.network().route(19.4553, 72.8120, VJTI_LAT, VJTI_LNG).orElseThrow();
        assertThat(j.legs().get(0).lineName()).isEqualTo("Western line");
        assertThat(j.legs().get(0).towards()).isEqualTo("Churchgate");
        assertThat(j.changes()).isEqualTo(1);
        assertThat(j.legs().get(1).fromStation()).isIn("Mahim Junction", "Dadar (Western)", "Dadar (Central)");
        assertThat(j.toStation()).isIn("King's Circle", "Matunga", "Vadala Road"); // the stations within walking distance of VJTI
    }

    @Test
    void nearestStationsArePublicAndNameTheirLines() throws Exception {
        mockMvc.perform(get("/api/v1/rail/nearest").param("lat", "19.0275").param("lng", "72.8500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Matunga"))
                .andExpect(jsonPath("$[0].lines[0]").value("Central line"))
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void anAdminCanTuneTimesAndOnlyNeighboursCanBeMeasured() throws Exception {
        MockHttpSession admin = createAdminAndLogin();
        RailNetwork.Journey before = rail.network().route(19.1862, 72.9760, VJTI_LAT, VJTI_LNG).orElseThrow();
        try {
            mockMvc.perform(put("/api/v1/admin/rail/settings").with(csrf()).session(admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"firstWaitMinutes\":15,\"changeMinutes\":6,\"maxWalkMinutes\":25}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.settings.firstWaitMinutes").value(15));
            RailNetwork.Journey after = rail.network().route(19.1862, 72.9760, VJTI_LAT, VJTI_LNG).orElseThrow();
            assertThat(after.totalMinutes()).isEqualTo(before.totalMinutes() + 7);

            // Thane and Matunga are not neighbours.
            mockMvc.perform(put("/api/v1/admin/rail/segments").with(csrf()).session(admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"stationA\":" + id("Thane") + ",\"stationB\":" + id("Matunga") + ",\"minutes\":5}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("NOT_NEIGHBOURS"));
        } finally {
            mockMvc.perform(put("/api/v1/admin/rail/settings").with(csrf()).session(admin)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"firstWaitMinutes\":8,\"changeMinutes\":6,\"maxWalkMinutes\":25}"));
        }
        MockHttpSession student = registerAndLogin(Role.STUDENT);
        mockMvc.perform(get("/api/v1/admin/rail").session(student)).andExpect(status().isForbidden());
    }

    @Test
    void aMeasuredSegmentTimeReplacesTheEstimate() throws Exception {
        MockHttpSession admin = createAdminAndLogin();
        String body = "{\"stationA\":" + id("Sion") + ",\"stationB\":" + id("Matunga");
        try {
            mockMvc.perform(put("/api/v1/admin/rail/segments").with(csrf()).session(admin)
                            .contentType(MediaType.APPLICATION_JSON).content(body + ",\"minutes\":4.5}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.lines[?(@.code == 'CENTRAL_KALYAN')].stops[8].minutesToNext").value(4.5))
                    .andExpect(jsonPath("$.lines[?(@.code == 'CENTRAL_KALYAN')].stops[8].measured").value(true));
        } finally {
            mockMvc.perform(put("/api/v1/admin/rail/segments").with(csrf()).session(admin)
                            .contentType(MediaType.APPLICATION_JSON).content(body + ",\"minutes\":null}"))
                    .andExpect(status().isOk());
        }
    }

    private long id(String name) {
        return rail.adminView().lines().stream().flatMap(l -> l.stops().stream())
                .filter(s -> s.station().equals(name)).findFirst().orElseThrow().stationId();
    }
}
