package com.campusnest.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.campusnest.recommendation.ParetoFrontier.Point;

class ParetoFrontierTest {

    @Test
    void keepsOnlyListingsThatNoOtherBeatsOnBothCostAndTime() {
        List<Long> best = ParetoFrontier.of(List.of(
                new Point(1L, 10_300, 8),    // close and mid-priced: frontier
                new Point(2L, 9_000, 10),    // cheaper, a bit further: frontier
                new Point(3L, 15_000, 33),   // dearer AND further than 1: dominated
                new Point(4L, 6_600, 17),    // cheapest: frontier
                new Point(5L, 9_500, 12)));  // beaten by 2 (cheaper and quicker): dominated
        assertThat(best).containsExactly(4L, 2L, 1L);
    }

    @Test
    void equalCostKeepsOnlyTheQuickerAndEqualTimeKeepsOnlyTheCheaper() {
        assertThat(ParetoFrontier.of(List.of(new Point(1L, 9_000, 20), new Point(2L, 9_000, 15)))).containsExactly(2L);
        assertThat(ParetoFrontier.of(List.of(new Point(1L, 9_000, 20), new Point(2L, 8_000, 20)))).containsExactly(2L);
    }

    @Test
    void identicalPointsAreBothKeptAndEmptyOrSingleInputsWork() {
        assertThat(ParetoFrontier.of(List.of(new Point(1L, 9_000, 20), new Point(2L, 9_000, 20)))).containsExactly(1L, 2L);
        assertThat(ParetoFrontier.of(List.of())).isEmpty();
        assertThat(ParetoFrontier.of(List.of(new Point(7L, 5_000, 90)))).containsExactly(7L);
    }
}
