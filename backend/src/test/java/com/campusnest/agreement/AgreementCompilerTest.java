package com.campusnest.agreement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.campusnest.agreement.AgreementCompiler.Clause;
import com.campusnest.agreement.AgreementCompiler.ClauseCategory;
import com.campusnest.agreement.AgreementCompiler.Party;
import com.campusnest.roommate.ConflictSimulator.Habits;
import com.campusnest.roommate.RoommateTypes.FoodPreference;
import com.campusnest.roommate.RoommateTypes.SleepSchedule;
import com.campusnest.roommate.RoommateTypes.Smoking;
import com.campusnest.roommate.RoommateTypes.StudyEnvironment;

/** B18. The sample pair is the demo data's Asha and Priya. */
class AgreementCompilerTest {

    private static final Party ASHA = new Party(new Habits("Asha K.", SleepSchedule.EARLY, StudyEnvironment.QUIET, 4, 2,
            Smoking.NON_SMOKER, true, FoodPreference.VEG), 8_000, 11_000);
    private static final Party PRIYA = new Party(new Habits("Priya N.", SleepSchedule.LATE, StudyEnvironment.LIVELY, 2, 4,
            Smoking.NON_SMOKER, false, FoodPreference.NON_VEG), 9_000, 13_000);

    private static Party twin(String name) {
        return new Party(new Habits(name, SleepSchedule.REGULAR, StudyEnvironment.MODERATE, 3, 2, Smoking.NON_SMOKER, false,
                FoodPreference.VEG), 8_000, 10_000);
    }

    private static Map<ClauseCategory, Clause> byCategory(List<Clause> clauses) {
        return clauses.stream().collect(Collectors.toMap(Clause::category, Function.identity()));
    }

    @Test
    void differencesBecomeCompromisesMarkedForDiscussion() {
        List<Clause> clauses = AgreementCompiler.compile(List.of(ASHA, PRIYA), 9_500);
        Map<ClauseCategory, Clause> c = byCategory(clauses);
        assertThat(clauses).hasSize(11); // 7 habit clauses (no morning rush) + 4 standard ones
        assertThat(c).doesNotContainKey(ClauseCategory.MORNING);

        assertThat(c.get(ClauseCategory.RENT).text()).startsWith("Rent is ₹9,500 per person per month");
        assertThat(c.get(ClauseCategory.RENT).needsDiscussion()).isFalse();

        Clause quiet = c.get(ClauseCategory.QUIET_HOURS);
        assertThat(quiet.text()).startsWith("Quiet hours are 22:00 to 08:00"); // Asha's bedtime to Priya's wake-up
        assertThat(quiet.basis()).isEqualTo("Asha K. sleeps early; Priya N. sleeps late.");
        assertThat(quiet.needsDiscussion()).isTrue();

        assertThat(c.get(ClauseCategory.STUDY).text()).startsWith("Quiet study time is 19:00–21:00");
        assertThat(c.get(ClauseCategory.STUDY).needsDiscussion()).isTrue();

        // Asha expects 1 guest evening, Priya 3: the compromise is one more than the fewest.
        assertThat(c.get(ClauseCategory.GUESTS).text()).startsWith("Guests at most 2 evenings a week");
        assertThat(c.get(ClauseCategory.GUESTS).needsDiscussion()).isTrue();

        assertThat(c.get(ClauseCategory.CLEANING).text()).contains("kept to Asha K.'s standard (4/5)");
        assertThat(c.get(ClauseCategory.KITCHEN).text()).contains("Asha K.'s utensils are never used for meat, fish or eggs");
        assertThat(c.get(ClauseCategory.KITCHEN).needsDiscussion()).isTrue();

        assertThat(c.get(ClauseCategory.SMOKING).text()).startsWith("This is a smoke-free home");
        assertThat(c.get(ClauseCategory.SMOKING).needsDiscussion()).isFalse();
        assertThat(c.get(ClauseCategory.BELONGINGS).needsDiscussion()).isFalse();
    }

    @Test
    void peopleWhoAgreeGetSettledClausesAndAMorningRota() {
        Map<ClauseCategory, Clause> c = byCategory(AgreementCompiler.compile(List.of(twin("Meera J."), twin("Neha S.")), null));
        assertThat(c.get(ClauseCategory.QUIET_HOURS).text()).startsWith("Quiet hours are 00:00 to 07:00");
        assertThat(c.get(ClauseCategory.QUIET_HOURS).needsDiscussion()).isFalse();
        assertThat(c.get(ClauseCategory.STUDY).text()).startsWith("Some noise while studying is fine");
        assertThat(c.get(ClauseCategory.KITCHEN).text()).startsWith("The kitchen is shared");
        assertThat(c.get(ClauseCategory.MORNING).text()).contains("in this order: Meera J. and Neha S.");
        // No rent known yet: the split is open for discussion.
        assertThat(c.get(ClauseCategory.RENT).needsDiscussion()).isTrue();
    }

    @Test
    void rentAboveSomeonesBudgetAndIndoorSmokingAreFlagged() {
        Party smoker = new Party(new Habits("Rohan M.", SleepSchedule.REGULAR, StudyEnvironment.MODERATE, 3, 2,
                Smoking.SMOKER, false, FoodPreference.VEG), 9_000, 12_000);
        Map<ClauseCategory, Clause> c = byCategory(AgreementCompiler.compile(List.of(ASHA, twin("Meera J."), smoker), 10_500));
        assertThat(c.get(ClauseCategory.RENT).needsDiscussion()).isTrue();
        assertThat(c.get(ClauseCategory.RENT).basis()).endsWith("The rent is above Meera J.'s budget.");
        assertThat(c.get(ClauseCategory.SMOKING).needsDiscussion()).isTrue();
        assertThat(c.get(ClauseCategory.SMOKING).basis()).isEqualTo("Rohan M. smokes; someone cannot live with a smoker.");
        assertThat(AgreementCompiler.names(List.of("A", "B", "C"))).isEqualTo("A, B and C");
    }

    @Test
    void onePersonIsNotAnAgreement() {
        assertThatThrownBy(() -> AgreementCompiler.compile(List.of(ASHA), null)).isInstanceOf(IllegalArgumentException.class);
    }
}
