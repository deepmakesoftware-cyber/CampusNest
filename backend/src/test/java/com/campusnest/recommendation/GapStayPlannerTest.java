package com.campusnest.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.campusnest.listing.ListingTypes.GenderPolicy;
import com.campusnest.listing.ListingTypes.RoomType;
import com.campusnest.recommendation.GapStayPlanner.Candidate;
import com.campusnest.recommendation.GapStayPlanner.Option;
import com.campusnest.recommendation.GapStayPlanner.Plan;
import com.campusnest.student.Gender;

class GapStayPlannerTest {

    private static Candidate c(long id, int rate, int minNights, GenderPolicy g, Integer minutes, RoomType... free) {
        return new Candidate(id, "L" + id, "Matunga", g, rate, minNights, List.of(free), minutes, "walk", 1.0, false);
    }

    @Test
    void ordersByTotalCostAndMarksCheapestAndQuickest() {
        Plan plan = GapStayPlanner.plan(15, Gender.FEMALE, List.of(
                c(1, 700, 1, GenderPolicy.ANY, 8, RoomType.DOUBLE),
                c(2, 400, 3, GenderPolicy.ANY, 35, RoomType.DORMITORY),
                c(3, 550, 2, GenderPolicy.FEMALE_ONLY, 20, RoomType.TRIPLE)));
        assertThat(plan.options()).extracting(Option::listingId).containsExactly(2L, 3L, 1L);
        Option first = plan.options().get(0);
        assertThat(first.totalCost()).isEqualTo(400 * 15);
        assertThat(first.nights()).isEqualTo(15);
        assertThat(first.cheapest()).isTrue();
        assertThat(first.quickest()).isFalse();
        assertThat(plan.options().get(2).quickest()).isTrue();
        assertThat(plan.excludedByReason()).isEmpty();
    }

    @Test
    void leavesOutFullWrongGenderAndTooShortStaysAndSaysWhy() {
        Plan plan = GapStayPlanner.plan(4, Gender.MALE, List.of(
                c(1, 500, 1, GenderPolicy.ANY, 10),                         // no free bed
                c(2, 500, 1, GenderPolicy.FEMALE_ONLY, 10, RoomType.DOUBLE), // women only
                c(3, 500, 7, GenderPolicy.ANY, 10, RoomType.DOUBLE),        // needs 7 nights, gap is 4
                c(4, 600, 4, GenderPolicy.MALE_ONLY, 12, RoomType.SINGLE))); // fits exactly
        assertThat(plan.options()).extracting(Option::listingId).containsExactly(4L);
        assertThat(plan.excludedByReason()).containsEntry(GapStayPlanner.NO_FREE_BED, 1)
                .containsEntry(GapStayPlanner.GENDER, 1).containsEntry(GapStayPlanner.TOO_SHORT, 1);
        // A single option is not labelled "cheapest" or "quickest": there is nothing to compare it with.
        assertThat(plan.options().get(0).cheapest()).isFalse();
        assertThat(plan.options().get(0).quickest()).isFalse();
    }

    @Test
    void unknownGenderSeesGenderRestrictedPlaces() {
        Plan plan = GapStayPlanner.plan(5, null, List.of(c(1, 500, 1, GenderPolicy.FEMALE_ONLY, 10, RoomType.DOUBLE)));
        assertThat(plan.options()).hasSize(1);
    }
}
