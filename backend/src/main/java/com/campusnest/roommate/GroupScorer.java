package com.campusnest.roommate;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.campusnest.roommate.CompatibilityScorer.Result;
import com.campusnest.roommate.CompatibilityScorer.Side;
import com.campusnest.roommate.RoommateDtos.PersonPreview;
import com.campusnest.roommate.RoommateTypes.SharingSize;

/**
 * B17 group score: how well one student fits a whole household. Pure, no Spring.
 *
 * 1. Score the student against EVERY member with the normal pair score ({@link CompatibilityScorer}).
 * 2. A dealbreaker with any one member (same gender only, cannot live with a smoker, budgets that do not overlap)
 *    rules the household out, and so does a rent per person above the student's maximum budget.
 * 3. Group % = 0.7 × average pair % + 0.3 × weakest pair %, rounded. Everyone shares the home, so one poor fit
 *    should pull the score down rather than be averaged away; the weakest member is named so it is never hidden.
 * 4. Notes (not scored): a student who said they want only one roommate is told how many people they would share with.
 */
public final class GroupScorer {

    static final double AVERAGE_WEIGHT = 0.7;
    static final double WEAKEST_WEIGHT = 0.3;

    private static final NumberFormat INR = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));

    private GroupScorer() {
    }

    public record Member(PersonPreview person, Side side) {
    }

    public record MemberMatch(PersonPreview person, Result result) {
    }

    public record GroupResult(boolean compatible, Integer percent, Integer averagePercent, Integer weakestPercent,
            String weakestMember, List<String> dealbreakers, List<String> notes, List<MemberMatch> members) {
    }

    public static GroupResult score(Side viewer, Integer rentPerPerson, List<Member> members) {
        List<MemberMatch> matches = new ArrayList<>();
        List<String> dealbreakers = new ArrayList<>();
        for (Member m : members) {
            Result r = CompatibilityScorer.score(viewer, m.side());
            matches.add(new MemberMatch(m.person(), r));
            r.dealbreakers().forEach(d -> dealbreakers.add(m.person().shortName() + ": " + d.text()));
        }
        if (rentPerPerson != null && rentPerPerson > viewer.budgetMax()) {
            dealbreakers.add("Rent ₹" + INR.format(rentPerPerson) + " per person is above your budget (up to ₹"
                    + INR.format(viewer.budgetMax()) + ").");
        }
        List<String> notes = new ArrayList<>();
        if (viewer.sharing() == SharingSize.ONE_ROOMMATE && members.size() >= 2) {
            notes.add("Asked for one roommate; this household would mean sharing with " + members.size() + " people.");
        }
        if (members.isEmpty() || !dealbreakers.isEmpty()) {
            return new GroupResult(false, null, null, null, null, dealbreakers, notes, matches);
        }
        double average = matches.stream().mapToInt(m -> m.result().percent()).average().orElse(0);
        MemberMatch weakest = matches.stream().min(Comparator.comparingInt(m -> m.result().percent())).orElseThrow();
        int percent = (int) Math.round(AVERAGE_WEIGHT * average + WEAKEST_WEIGHT * weakest.result().percent());
        return new GroupResult(true, percent, (int) Math.round(average), weakest.result().percent(),
                weakest.person().shortName(), List.of(), notes, matches);
    }
}
