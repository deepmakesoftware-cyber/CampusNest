package com.campusnest.roommate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.campusnest.roommate.CompatibilityScorer.Side;
import com.campusnest.roommate.GroupScorer.GroupResult;
import com.campusnest.roommate.GroupScorer.Member;
import com.campusnest.roommate.RoommateDtos.PersonPreview;
import com.campusnest.roommate.RoommateTypes.FoodPreference;
import com.campusnest.roommate.RoommateTypes.SharingSize;
import com.campusnest.roommate.RoommateTypes.SleepSchedule;
import com.campusnest.roommate.RoommateTypes.Smoking;
import com.campusnest.roommate.RoommateTypes.StudyEnvironment;
import com.campusnest.student.Gender;

/** B17 group score. Numbers can be recalculated by hand from docs/ALGORITHMS.md (group matching). */
class GroupScorerTest {

    private static final Side ASHA = CompatibilityScorerTest.asha();

    /** Meera from CompatibilityScorerTest: a 45% pair match with Asha. */
    private static final Side MEERA = new Side(Gender.FEMALE, 9_000, 12_000, Set.of("Dadar", "Sion"), false,
            SleepSchedule.LATE, Smoking.NON_SMOKER, false, StudyEnvironment.LIVELY, 2, 4, FoodPreference.NON_VEG,
            SharingSize.EITHER, false);

    private static Member member(String shortName, Side side) {
        PersonPreview p = new PersonPreview(1L, shortName, "VJTI", "MCA", (short) 1, null, side.sleep(), side.study(),
                side.cleanliness(), side.guests(), side.smoking(), side.food(), side.sharing(), List.copyOf(side.localities()),
                side.anywhere());
        return new Member(p, side);
    }

    @Test
    void weakestMemberPullsTheGroupScoreDown() {
        // pairs: 100 (twin of Asha) and 45 (Meera) -> average 72.5, weakest 45 -> 0.7*72.5 + 0.3*45 = 64.25 -> 64
        GroupResult r = GroupScorer.score(ASHA, 9_000, List.of(member("Priya S.", ASHA), member("Meera J.", MEERA)));
        assertThat(r.compatible()).isTrue();
        assertThat(r.averagePercent()).isEqualTo(73); // 72.5 rounds half up
        assertThat(r.weakestPercent()).isEqualTo(45);
        assertThat(r.weakestMember()).isEqualTo("Meera J.");
        assertThat(r.percent()).isEqualTo(64);
        assertThat(r.members()).hasSize(2);
        // Asha wants one roommate; this household would make three people.
        assertThat(r.notes()).containsExactly("Asked for one roommate; this household would mean sharing with 2 people.");
    }

    @Test
    void identicalHouseholdIsAHundredPercent() {
        GroupResult r = GroupScorer.score(ASHA, null, List.of(member("A.", ASHA), member("B.", ASHA), member("C.", ASHA)));
        assertThat(r.percent()).isEqualTo(100);
        assertThat(r.dealbreakers()).isEmpty();
    }

    @Test
    void aDealbreakerWithAnyOneMemberRulesTheHouseholdOut() {
        Side smoker = new Side(Gender.FEMALE, 8_000, 11_000, Set.of("Matunga"), false, SleepSchedule.EARLY,
                Smoking.SMOKER, false, StudyEnvironment.QUIET, 4, 2, FoodPreference.VEG, SharingSize.ONE_ROOMMATE, false);
        Side strictAsha = new Side(ASHA.gender(), ASHA.budgetMin(), ASHA.budgetMax(), ASHA.localities(), ASHA.anywhere(),
                ASHA.sleep(), ASHA.smoking(), true, ASHA.study(), ASHA.cleanliness(), ASHA.guests(), ASHA.food(),
                ASHA.sharing(), ASHA.sameGenderOnly());
        GroupResult r = GroupScorer.score(strictAsha, 9_000, List.of(member("Priya S.", ASHA), member("Kavya R.", smoker)));
        assertThat(r.compatible()).isFalse();
        assertThat(r.percent()).isNull();
        assertThat(r.dealbreakers()).hasSize(1).first().asString().startsWith("Kavya R.: ");
    }

    @Test
    void rentAboveTheStudentsBudgetRulesTheHouseholdOut() {
        GroupResult r = GroupScorer.score(ASHA, 12_500, List.of(member("Priya S.", ASHA)));
        assertThat(r.compatible()).isFalse();
        assertThat(r.notes()).isEmpty(); // one member: exactly the one roommate she asked for
        assertThat(r.dealbreakers()).containsExactly("Rent ₹12,500 per person is above your budget (up to ₹11,000).");
    }

    @Test
    void anEmptyHouseholdIsNeverAMatch() {
        assertThat(GroupScorer.score(ASHA, null, List.of()).compatible()).isFalse();
    }
}
