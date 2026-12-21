package com.campusnest.commute;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Walking and bus time rules. Train journeys are tested in RailNetworkTest. */
class CommuteModelTest {

    @Test
    void busTimeIncludesWaiting() {
        assertThat(CommuteModel.busMinutes(13.0)).isEqualTo(60 + CommuteModel.BUS_WAIT_MINUTES);
    }

    @Test
    void walkingUsesTheRoadDetourAndWalkingSpeed() {
        // 1 km straight = 1.3 km of road at 4.5 km/h = 17.3 min, rounded up.
        assertThat(CommuteModel.walkMinutes(1.0)).isEqualTo(18);
    }
}
