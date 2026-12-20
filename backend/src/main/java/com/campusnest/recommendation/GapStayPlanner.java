package com.campusnest.recommendation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.campusnest.listing.ListingTypes.GenderPolicy;
import com.campusnest.listing.ListingTypes.RoomType;
import com.campusnest.student.Gender;

/**
 * B15 gap-stay planner, the pure part. A student arrives before their chosen room is free ("15 din mai khaali hone
 * wala hai") and needs somewhere to stay for those nights. Only owners who said they take short stays are offered,
 * at the nightly rate they set; nothing is guessed.
 *
 * Rules: the listing must have a free bed now, accept the student's gender, and accept a stay this short (its minimum
 * nights ≤ the gap). Options are ordered by total cost (nights × nightly rate), then commute time; the cheapest and
 * the quickest to college are marked.
 */
public final class GapStayPlanner {

    private GapStayPlanner() {
    }

    public record Candidate(Long listingId, String title, String locality, GenderPolicy genderPolicy, int nightlyRate,
            int minNights, List<RoomType> freeRoomTypes, Integer commuteMinutes, String commuteMethod,
            Double kmToTarget, boolean sampleData) {
    }

    public record Option(Long listingId, String title, String locality, GenderPolicy genderPolicy, int nightlyRate,
            int minNights, int nights, int totalCost, List<RoomType> freeRoomTypes, Integer commuteMinutes,
            String commuteMethod, Double kmToTarget, boolean sampleData, boolean cheapest, boolean quickest) {
    }

    /** Options plus how many short-stay listings were left out, by reason (shown so the list is explainable). */
    public record Plan(List<Option> options, Map<String, Integer> excludedByReason) {
    }

    static final String NO_FREE_BED = "No free bed right now";
    static final String GENDER = "Not open to your gender";
    static final String TOO_SHORT = "Needs a longer stay than your gap";

    public static Plan plan(int nights, Gender gender, List<Candidate> candidates) {
        Map<String, Integer> excluded = new TreeMap<>();
        List<Candidate> kept = new ArrayList<>();
        for (Candidate c : candidates) {
            String reason = c.freeRoomTypes().isEmpty() ? NO_FREE_BED
                    : !SuitabilityScorer.genderAllowed(c.genderPolicy(), gender) ? GENDER
                            : c.minNights() > nights ? TOO_SHORT : null;
            if (reason == null) {
                kept.add(c);
            } else {
                excluded.merge(reason, 1, Integer::sum);
            }
        }
        kept.sort(Comparator.comparingInt((Candidate c) -> c.nightlyRate())
                .thenComparing(c -> c.commuteMinutes() == null ? Integer.MAX_VALUE : c.commuteMinutes())
                .thenComparing(Candidate::title));
        int cheapest = kept.stream().mapToInt(Candidate::nightlyRate).min().orElse(-1);
        int quickest = kept.stream().filter(c -> c.commuteMinutes() != null).mapToInt(Candidate::commuteMinutes).min().orElse(-1);
        boolean severalRates = kept.stream().map(Candidate::nightlyRate).distinct().count() > 1;
        boolean severalTimes = kept.stream().map(Candidate::commuteMinutes).filter(m -> m != null).distinct().count() > 1;
        List<Option> options = kept.stream().map(c -> new Option(c.listingId(), c.title(), c.locality(), c.genderPolicy(),
                c.nightlyRate(), c.minNights(), nights, c.nightlyRate() * nights, c.freeRoomTypes(), c.commuteMinutes(),
                c.commuteMethod(), c.kmToTarget(), c.sampleData(),
                severalRates && c.nightlyRate() == cheapest,
                severalTimes && c.commuteMinutes() != null && c.commuteMinutes() == quickest)).toList();
        return new Plan(options, excluded);
    }
}
