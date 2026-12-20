package com.campusnest.roommate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.campusnest.roommate.ConflictSimulator.Category;
import com.campusnest.roommate.ConflictSimulator.CategoryResult;
import com.campusnest.roommate.ConflictSimulator.Habits;
import com.campusnest.roommate.ConflictSimulator.Risk;
import com.campusnest.roommate.ConflictSimulator.Simulation;
import com.campusnest.roommate.ConflictSimulator.State;
import com.campusnest.roommate.RoommateTypes.FoodPreference;
import com.campusnest.roommate.RoommateTypes.SleepSchedule;
import com.campusnest.roommate.RoommateTypes.Smoking;
import com.campusnest.roommate.RoommateTypes.StudyEnvironment;

/** B20. Expected numbers can be recalculated by hand from the assumptions in docs/ALGORITHMS.md (conflict simulator). */
class ConflictSimulatorTest {

    private static Habits person(String name, SleepSchedule sleep) {
        return new Habits(name, sleep, StudyEnvironment.QUIET, 4, 1, Smoking.NON_SMOKER, false, FoodPreference.VEG);
    }

    private static Map<Category, CategoryResult> byCategory(Simulation s) {
        return s.categories().stream().collect(Collectors.toMap(CategoryResult::category, Function.identity()));
    }

    @Test
    void sleepModelFollowsTheStatedAssumptions() {
        // Early sleeper: asleep 22:00–06:00 on weekdays.
        assertThat(ConflictSimulator.asleep(SleepSchedule.EARLY, 0, 22)).isTrue();
        assertThat(ConflictSimulator.asleep(SleepSchedule.EARLY, 1, 5)).isTrue();
        assertThat(ConflictSimulator.asleep(SleepSchedule.EARLY, 1, 6)).isFalse();
        // Late sleeper on Friday night: asleep from 03:00 (an hour later), up at 09:00 on Saturday.
        assertThat(ConflictSimulator.asleep(SleepSchedule.LATE, 5, 2)).isFalse();
        assertThat(ConflictSimulator.asleep(SleepSchedule.LATE, 5, 3)).isTrue();
        assertThat(ConflictSimulator.asleep(SleepSchedule.LATE, 5, 8)).isTrue();
        assertThat(ConflictSimulator.asleep(SleepSchedule.LATE, 5, 9)).isFalse();
        // Regular sleeper: asleep at midnight.
        assertThat(ConflictSimulator.asleep(SleepSchedule.REGULAR, 2, 23)).isFalse();
        assertThat(ConflictSimulator.asleep(SleepSchedule.REGULAR, 3, 0)).isTrue();
        // At college on weekdays, studying at 19:00.
        Habits asha = person("Asha K.", SleepSchedule.EARLY);
        assertThat(ConflictSimulator.state(asha, 2, 10)).isEqualTo(State.OUT);
        assertThat(ConflictSimulator.state(asha, 2, 19)).isEqualTo(State.STUDYING);
        assertThat(ConflictSimulator.state(asha, 6, 10)).isEqualTo(State.HOME);
    }

    @Test
    void twinsOnlyQueueForTheBathroom() {
        Simulation s = ConflictSimulator.simulate(person("Asha K.", SleepSchedule.REGULAR), person("Meera J.", SleepSchedule.REGULAR));
        assertThat(s.week()).hasSize(168);
        assertThat(s.week()).allMatch(h -> h.clash() == null);
        Map<Category, CategoryResult> r = byCategory(s);
        assertThat(r.get(Category.SLEEP).risk()).isEqualTo(Risk.NONE);
        assertThat(r.get(Category.SLEEP).suggestion()).isNull();
        assertThat(r.get(Category.MORNING).total()).isEqualTo(5); // both up at 07:00, Monday to Friday
        assertThat(r.get(Category.MORNING).risk()).isEqualTo(Risk.MEDIUM);
        assertThat(s.overall()).isEqualTo(Risk.MEDIUM);
        assertThat(s.categories().get(0).category()).isEqualTo(Category.MORNING); // riskiest first
    }

    @Test
    void earlyAndRegularSleepersClashOneHourEachEndOfTheDay() {
        Simulation s = ConflictSimulator.simulate(person("Asha K.", SleepSchedule.EARLY), person("Meera J.", SleepSchedule.REGULAR));
        CategoryResult sleep = byCategory(s).get(Category.SLEEP);
        // Evenings: 22:00 and 23:00 Sun–Thu (10) + 23:00 and 00:00 on Fri and Sat nights (4).
        // Mornings: 06:00 Mon–Fri (5) + 07:00 Sat, Sun (2). All mild: 21.
        assertThat(sleep.total()).isEqualTo(21);
        assertThat(sleep.risk()).isEqualTo(Risk.MEDIUM);
        assertThat(sleep.examples()).isNotEmpty();
        assertThat(sleep.examples().get(0).text()).isIn("Meera J. is asleep; Asha K. is up (lights, movement).",
                "Asha K. is asleep; Meera J. is up (lights, movement).");
        assertThat(sleep.suggestion()).startsWith("Quiet hours from 22:00");
        assertThat(byCategory(s).get(Category.MORNING).total()).isZero();
    }

    @Test
    void aLivelyStudierNextToAQuietOneIsAHighStudyRisk() {
        Habits quiet = person("Asha K.", SleepSchedule.REGULAR);
        Habits lively = new Habits("Priya N.", SleepSchedule.REGULAR, StudyEnvironment.LIVELY, 4, 1, Smoking.NON_SMOKER,
                false, FoodPreference.VEG);
        CategoryResult study = byCategory(ConflictSimulator.simulate(quiet, lively)).get(Category.STUDY);
        // 19:00 and 20:00 on 5 weekdays + 11:00 on 2 weekend days = 12 noisy study hours x 3.
        assertThat(study.total()).isEqualTo(36);
        assertThat(study.risk()).isEqualTo(Risk.HIGH);
        assertThat(study.examples().get(0).text()).isEqualTo("Asha K. wants to study quietly; Priya N. has music or calls on.");
        // A "some noise is fine" studier does not mind the music.
        Habits moderate = quiet.with(null, StudyEnvironment.MODERATE, null, null);
        assertThat(byCategory(ConflictSimulator.simulate(moderate, lively)).get(Category.STUDY).risk()).isEqualTo(Risk.NONE);
    }

    @Test
    void guestsFoodCleaningAndSmokingAreCountedPerWeek() {
        Habits asha = new Habits("Asha K.", SleepSchedule.EARLY, StudyEnvironment.QUIET, 4, 2, Smoking.NON_SMOKER, true,
                FoodPreference.VEG);
        Habits rohan = new Habits("Rohan M.", SleepSchedule.EARLY, StudyEnvironment.QUIET, 2, 5, Smoking.SMOKER, false,
                FoodPreference.NON_VEG);
        Map<Category, CategoryResult> r = byCategory(ConflictSimulator.simulate(asha, rohan));

        assertThat(r.get(Category.GUESTS).total()).isEqualTo(4); // 5 evenings vs 1
        assertThat(r.get(Category.GUESTS).risk()).isEqualTo(Risk.HIGH);
        assertThat(r.get(Category.GUESTS).suggestion()).startsWith("Guests at most 2 evenings a week");

        assertThat(r.get(Category.KITCHEN).total()).isEqualTo(3); // meat or fish on Tue, Fri, Sun
        assertThat(r.get(Category.KITCHEN).risk()).isEqualTo(Risk.MEDIUM);

        assertThat(r.get(Category.CLEANING).total()).isEqualTo(3); // 4/5 vs 2/5
        assertThat(r.get(Category.CLEANING).risk()).isEqualTo(Risk.MEDIUM);

        assertThat(r.get(Category.SMOKING).total()).isEqualTo(7); // indoor smoker, and Asha cannot live with one
        assertThat(r.get(Category.SMOKING).risk()).isEqualTo(Risk.HIGH);

        // Rohan's guests (18:00–22:00 on Mon, Wed, Thu, Fri) overlap Asha's study time 19:00–21:00: 8 hours x 3.
        assertThat(r.get(Category.STUDY).total()).isEqualTo(24);
        assertThat(r.get(Category.STUDY).examples()).anyMatch(m -> m.text().equals("Asha K. wants to study quietly; Rohan M. has guests over."));
    }

    @Test
    void seriousMomentsAreListedFirstAndSmallHoursBelongToTheNightBefore() {
        Habits asha = person("Asha K.", SleepSchedule.EARLY);
        Habits priya = new Habits("Priya N.", SleepSchedule.LATE, StudyEnvironment.LIVELY, 2, 4, Smoking.NON_SMOKER,
                false, FoodPreference.NON_VEG);
        CategoryResult sleep = byCategory(ConflictSimulator.simulate(asha, priya)).get(Category.SLEEP);
        assertThat(sleep.examples().get(0).text()).isEqualTo("Asha K. is asleep; Priya N. has music or calls on.");
        assertThat(ConflictSimulator.when(0, 1)).isEqualTo("Sun night 01:00");
        assertThat(ConflictSimulator.when(4, 23)).isEqualTo("Fri 23:00");
    }

    @Test
    void whatIfChangesOnlyTheGivenHabits() {
        Habits asha = person("Asha K.", SleepSchedule.EARLY);
        Habits later = asha.with(SleepSchedule.REGULAR, null, 3, null);
        assertThat(later.sleep()).isEqualTo(SleepSchedule.REGULAR);
        assertThat(later.guests()).isEqualTo(3);
        assertThat(later.study()).isEqualTo(StudyEnvironment.QUIET);
        assertThat(later.cleanliness()).isEqualTo(4);
    }
}
