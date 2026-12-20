package com.campusnest.roommate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.campusnest.roommate.RoommateTypes.FoodPreference;
import com.campusnest.roommate.RoommateTypes.SleepSchedule;
import com.campusnest.roommate.RoommateTypes.Smoking;
import com.campusnest.roommate.RoommateTypes.StudyEnvironment;

/**
 * B20 anticipated-conflict simulator. Pure, no Spring.
 *
 * Turns two people's stated habits into a typical week (Monday to Sunday, hour by hour) using the fixed assumptions in
 * {@link #ASSUMPTIONS}, then counts the hours and evenings where the two routines clash. It is a conversation starter,
 * not a prediction: real weeks vary, and the page says so.
 *
 * Weights: a "mild" clash hour counts 1 (one person is up while the other sleeps), a "severe" one counts 3 (noise or
 * guests while the other sleeps or studies). Each category turns its weekly total into a risk level with the
 * thresholds in {@link Category}.
 */
public final class ConflictSimulator {

    public static final List<String> DAYS = List.of("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun");

    public static final List<String> ASSUMPTIONS = List.of(
            "College 9:00–17:00, Monday to Friday, for both of you.",
            "You share a bedroom. With separate bedrooms, being up while the other sleeps matters much less.",
            "Asleep from: early sleeper 22:00, regular midnight, late 02:00 (as in the roommate profile). Up at 6:00, 7:00 and 8:00. An hour later on Friday and Saturday nights, and an hour later up on Saturday and Sunday.",
            "Study at home 19:00–21:00 on weekdays and 11:00–12:00 at weekends.",
            "A \"lively\" studier plays music or takes calls in the evening; \"moderate\" only on Friday and Saturday evenings. A quiet studier minds music and guests; \"some noise is fine\" minds only guests.",
            "Guests (1–5): 1 = never, 2 = Saturday, 3 = Wednesday and Saturday, 4 = Wednesday, Friday and Saturday, 5 = five evenings. Guests stay 18:00–22:00, until 23:00 on Friday and Saturday.",
            "Dinner is cooked around 20:00. A non-vegetarian cooks meat or fish on Tuesday, Friday and Sunday; an eggetarian cooks eggs on Tuesday and Friday.",
            "Cleanliness (1–5): every point of difference adds tidy-up disagreements (1 point = once a week, 2 = three times, 3 or more = five times).");

    public enum State {
        ASLEEP,
        OUT,
        STUDYING,
        HOME,
        GUESTS,
        NOISY
    }

    public enum Risk {
        NONE,
        LOW,
        MEDIUM,
        HIGH
    }

    /** Categories and the weekly totals at which they become LOW / MEDIUM / HIGH (inclusive lower bounds). */
    public enum Category {
        SLEEP("Sleep and night-time noise", 1, 8, 30),
        STUDY("Quiet study time", 1, 3, 7),
        GUESTS("Guests", 1, 2, 4),
        MORNING("Morning bathroom rush", 1, 3, 6),
        CLEANING("Cleaning and tidiness", 1, 3, 5),
        KITCHEN("Kitchen and food", 1, 2, 4),
        SMOKING("Smoking", 1, 5, 7);

        private final String label;
        private final int low;
        private final int medium;
        private final int high;

        Category(String label, int low, int medium, int high) {
            this.label = label;
            this.low = low;
            this.medium = medium;
            this.high = high;
        }

        public String label() {
            return label;
        }

        Risk riskFor(int total) {
            return total >= high ? Risk.HIGH : total >= medium ? Risk.MEDIUM : total >= low ? Risk.LOW : Risk.NONE;
        }
    }

    /** What the simulation needs about one person. */
    public record Habits(String name, SleepSchedule sleep, StudyEnvironment study, int cleanliness, int guests,
            Smoking smoking, boolean cannotLiveWithSmoker, FoodPreference food) {

        public static Habits of(String name, RoommateProfile p) {
            return new Habits(name, p.getSleepSchedule(), p.getStudyEnvironment(), p.getCleanliness(), p.getGuests(),
                    p.getSmoking(), p.isCannotLiveWithSmoker(), p.getFoodPreference());
        }

        Habits with(SleepSchedule s, StudyEnvironment st, Integer g, Integer c) {
            return new Habits(name, s == null ? sleep : s, st == null ? study : st, c == null ? cleanliness : c,
                    g == null ? guests : g, smoking, cannotLiveWithSmoker, food);
        }
    }

    /** One hour of the simulated week. {@code clash} is null when nothing clashes. */
    public record Hour(int day, int hour, State a, State b, Category clash, boolean severe) {
    }

    public record Moment(String when, String text) {
    }

    public record CategoryResult(Category category, String label, Risk risk, int total, String measure,
            List<Moment> examples, String explanation, String suggestion) {
    }

    public record Simulation(String nameA, String nameB, Risk overall, List<CategoryResult> categories,
            List<Hour> week, List<String> assumptions) {
    }

    private ConflictSimulator() {
    }

    // ---------------- the week ----------------

    /** Weekday bedtime in hours after midnight of the evening (24 = midnight, 26 = 02:00). */
    public static int baseBed(SleepSchedule s) {
        return switch (s) {
            case EARLY -> 22;
            case REGULAR -> 24; // midnight
            case LATE -> 26; // 02:00 the next day
        };
    }

    public static int baseWake(SleepSchedule s) {
        return switch (s) {
            case EARLY -> 6;
            case REGULAR -> 7;
            case LATE -> 8;
        };
    }

    /** Bedtime of the night that starts on {@code day}, in hours after that day's midnight (may be 24 or more). */
    static int bed(SleepSchedule s, int day) {
        return baseBed(s) + (day == 4 || day == 5 ? 1 : 0);
    }

    static int wake(SleepSchedule s, int day) {
        return baseWake(s) + (day == 5 || day == 6 ? 1 : 0);
    }

    static boolean asleep(SleepSchedule s, int day, int hour) {
        int previous = (day + 6) % 7;
        return (hour + 24 >= bed(s, previous) && hour < wake(s, day)) || hour >= bed(s, day);
    }

    static boolean weekend(int day) {
        return day >= 5;
    }

    static boolean atCollege(int day, int hour) {
        return !weekend(day) && hour >= 9 && hour < 17;
    }

    static boolean studyTime(int day, int hour) {
        return weekend(day) ? hour == 11 : hour == 19 || hour == 20;
    }

    static boolean guestEvening(int guests, int day) {
        return switch (guests) {
            case 1 -> false;
            case 2 -> day == 5;
            case 3 -> day == 2 || day == 5;
            case 4 -> day == 2 || day == 4 || day == 5;
            default -> day != 1 && day != 6; // 5: Mon, Wed, Thu, Fri, Sat
        };
    }

    static int guestEvenings(int guests) {
        int n = 0;
        for (int d = 0; d < 7; d++) {
            n += guestEvening(guests, d) ? 1 : 0;
        }
        return n;
    }

    static boolean guestHour(int guests, int day, int hour) {
        int until = day == 4 || day == 5 ? 23 : 22;
        return guestEvening(guests, day) && hour >= 18 && hour < until;
    }

    static boolean noisy(StudyEnvironment study, int day, int hour) {
        return switch (study) {
            case LIVELY -> hour >= (weekend(day) ? 14 : 19);
            case MODERATE -> (day == 4 || day == 5) && hour >= 20;
            case QUIET -> false;
        };
    }

    static State state(Habits h, int day, int hour) {
        if (asleep(h.sleep(), day, hour)) {
            return State.ASLEEP;
        }
        if (atCollege(day, hour)) {
            return State.OUT;
        }
        if (guestHour(h.guests(), day, hour)) {
            return State.GUESTS;
        }
        if (studyTime(day, hour)) {
            return h.study() == StudyEnvironment.LIVELY ? State.NOISY : State.STUDYING;
        }
        if (noisy(h.study(), day, hour)) {
            return State.NOISY;
        }
        return State.HOME;
    }

    private static boolean loud(State s) {
        return s == State.NOISY || s == State.GUESTS;
    }

    /** A quiet studier minds music and guests; a "some noise is fine" studier minds only guests. */
    static boolean disturbs(Habits studier, State other) {
        return other == State.GUESTS || other == State.NOISY && studier.study() == StudyEnvironment.QUIET;
    }

    // ---------------- simulation ----------------

    public static Simulation simulate(Habits a, Habits b) {
        List<Hour> week = new ArrayList<>(168);
        Map<Category, Integer> totals = new EnumMap<>(Category.class);
        Map<Category, List<Moment>> severeExamples = new EnumMap<>(Category.class);
        Map<Category, List<Moment>> mildExamples = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            totals.put(c, 0);
            severeExamples.put(c, new ArrayList<>());
            mildExamples.put(c, new ArrayList<>());
        }

        for (int d = 0; d < 7; d++) {
            for (int h = 0; h < 24; h++) {
                State sa = state(a, d, h);
                State sb = state(b, d, h);
                Category clash = null;
                boolean severe = false;
                String text = null;
                if (sa == State.ASLEEP && sb != State.ASLEEP || sb == State.ASLEEP && sa != State.ASLEEP) {
                    Habits sleeper = sa == State.ASLEEP ? a : b;
                    Habits awake = sa == State.ASLEEP ? b : a;
                    State awakeState = sa == State.ASLEEP ? sb : sa;
                    if (awakeState != State.OUT) {
                        clash = Category.SLEEP;
                        severe = loud(awakeState);
                        text = sleeper.name() + " is asleep; " + awake.name()
                                + (awakeState == State.GUESTS ? " has guests over."
                                        : awakeState == State.NOISY ? " has music or calls on." : " is up (lights, movement).");
                    }
                } else if (sa == State.STUDYING && disturbs(a, sb) || sb == State.STUDYING && disturbs(b, sa)) {
                    Habits student = sa == State.STUDYING ? a : b;
                    Habits other = sa == State.STUDYING ? b : a;
                    State otherState = sa == State.STUDYING ? sb : sa;
                    clash = Category.STUDY;
                    severe = true;
                    text = student.name() + " wants to study quietly; " + other.name()
                            + (otherState == State.GUESTS ? " has guests over." : " has music or calls on.");
                }
                if (clash != null) {
                    totals.merge(clash, severe ? 3 : 1, Integer::sum);
                    addExample((severe ? severeExamples : mildExamples).get(clash), when(d, h), text);
                }
                week.add(new Hour(d, h, sa, sb, clash, severe));
            }
        }

        Map<Category, List<Moment>> examples = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            // Serious moments first: they are the ones worth talking about.
            List<Moment> merged = new ArrayList<>(severeExamples.get(c));
            mildExamples.get(c).forEach(m -> addExample(merged, m.when(), m.text()));
            examples.put(c, merged.subList(0, Math.min(3, merged.size())));
        }

        List<CategoryResult> results = new ArrayList<>();
        results.add(sleepResult(a, b, totals.get(Category.SLEEP), examples.get(Category.SLEEP)));
        results.add(studyResult(a, b, totals.get(Category.STUDY), examples.get(Category.STUDY)));
        results.add(guestsResult(a, b));
        results.add(morningResult(a, b));
        results.add(cleaningResult(a, b));
        results.add(kitchenResult(a, b));
        results.add(smokingResult(a, b));

        Risk overall = results.stream().map(CategoryResult::risk).max(Enum::compareTo).orElse(Risk.NONE);
        results.sort((x, y) -> y.risk().compareTo(x.risk())); // riskiest first; stable within a level
        return new Simulation(a.name(), b.name(), overall, results, week, ASSUMPTIONS);
    }

    private static void addExample(List<Moment> list, String when, String text) {
        if (list.size() < 3 && list.stream().noneMatch(m -> m.text().equals(text))) {
            list.add(new Moment(when, text));
        }
    }

    /** "Tue 23:00"; small hours belong to the night before ("Sun night 01:00"). */
    static String when(int day, int hour) {
        return hour < 6 ? DAYS.get((day + 6) % 7) + " night " + hh(hour) : DAYS.get(day) + " " + hh(hour);
    }

    static String hh(int hour) {
        return String.format("%02d:00", hour);
    }

    private static CategoryResult result(Category c, int total, String measure, List<Moment> examples,
            String explanation, String suggestion) {
        Risk risk = c.riskFor(total);
        return new CategoryResult(c, c.label(), risk, total, measure, examples, explanation,
                risk == Risk.NONE ? null : suggestion);
    }

    private static CategoryResult sleepResult(Habits a, Habits b, int total, List<Moment> examples) {
        String explanation = a.sleep() == b.sleep()
                ? "You keep the same hours, so one of you is rarely up while the other sleeps."
                : "Different bedtimes or wake-up times mean one of you is up while the other sleeps.";
        int quietFrom = Math.min(baseBed(a.sleep()), baseBed(b.sleep())) % 24;
        return result(Category.SLEEP, total, "clash points a week (1 per hour up, 3 per hour of noise)", examples,
                explanation, "Quiet hours from " + hh(quietFrom) + ": headphones, a small lamp instead of the main light, and calls outside the room.");
    }

    private static CategoryResult studyResult(Habits a, Habits b, int total, List<Moment> examples) {
        return result(Category.STUDY, total, "clash points a week (3 per noisy study hour)", examples,
                total == 0 ? "No one is noisy while the other is studying." : "One of you studies in silence while the other is noisy or has guests.",
                "Quiet study time 19:00–21:00 on weekdays; music only with headphones, and guests after 21:00.");
    }

    private static CategoryResult guestsResult(Habits a, Habits b) {
        int ea = guestEvenings(a.guests());
        int eb = guestEvenings(b.guests());
        // Guest evenings beyond what the other person would invite themselves.
        int total = Math.max(0, ea - eb) + Math.max(0, eb - ea);
        Habits more = ea >= eb ? a : b;
        Habits fewer = ea >= eb ? b : a;
        List<Moment> examples = new ArrayList<>();
        for (int d = 0; d < 7 && examples.size() < 3; d++) {
            if (guestEvening(more.guests(), d) && !guestEvening(fewer.guests(), d)) {
                examples.add(new Moment(DAYS.get(d) + " evening", more.name() + " has friends over; " + fewer.name() + " would not."));
            }
        }
        String explanation = total == 0 ? "You expect about the same number of guest evenings ("
                + ea + " a week)." : more.name() + " expects " + Math.max(ea, eb) + " guest evenings a week; "
                + fewer.name() + " " + Math.min(ea, eb) + ".";
        return result(Category.GUESTS, total, "guest evenings a week that one of you would not choose", examples, explanation,
                "Guests at most " + Math.max(1, Math.min(ea, eb) + 1) + " evenings a week, out by 22:00 (23:00 on Friday and Saturday), and tell each other a day ahead. No overnight guests without asking.");
    }

    private static CategoryResult morningResult(Habits a, Habits b) {
        // Weekday mornings when both get up in the same hour and must leave for college.
        int total = 0;
        for (int d = 0; d < 5; d++) {
            total += wake(a.sleep(), d) == wake(b.sleep(), d) ? 1 : 0;
        }
        String at = hh(baseWake(a.sleep()));
        List<Moment> examples = total == 0 ? List.of()
                : List.of(new Moment("Mon–Fri " + at, "You both get up at " + at + " and need the bathroom before college."));
        return result(Category.MORNING, total, "weekday mornings with both of you in a rush", examples,
                total == 0 ? "You get up at different times, so the bathroom is free." : "You get up in the same hour on weekdays.",
                a.name() + " uses the bathroom first (" + at + "–" + at.substring(0, 3) + "20), " + b.name() + " next (" + at.substring(0, 3) + "20–" + at.substring(0, 3) + "40); swap every week.");
    }

    private static CategoryResult cleaningResult(Habits a, Habits b) {
        int diff = Math.abs(a.cleanliness() - b.cleanliness());
        int total = diff == 0 ? 0 : diff == 1 ? 1 : diff == 2 ? 3 : 5;
        Habits tidier = a.cleanliness() >= b.cleanliness() ? a : b;
        Habits relaxed = a.cleanliness() >= b.cleanliness() ? b : a;
        List<Moment> examples = total == 0 ? List.of()
                : List.of(new Moment("Most evenings", tidier.name() + " (" + tidier.cleanliness() + "/5) finds dishes or clothes left out by "
                        + relaxed.name() + " (" + relaxed.cleanliness() + "/5)."));
        return result(Category.CLEANING, total, "tidy-up disagreements a week", examples,
                total == 0 ? "You rate tidiness the same." : "You rate tidiness " + diff + " point" + (diff == 1 ? "" : "s") + " apart.",
                "A weekly chore rota (sweeping, bathroom, rubbish), dishes washed the same night, and shared areas cleared before bed.");
    }

    private static int nonVegDays(FoodPreference f) {
        return f == FoodPreference.NON_VEG ? 3 : f == FoodPreference.EGGETARIAN ? 2 : 0;
    }

    private static boolean minds(FoodPreference f, FoodPreference cooked) {
        if (f == FoodPreference.VEGAN) {
            return cooked == FoodPreference.NON_VEG || cooked == FoodPreference.EGGETARIAN;
        }
        if (f == FoodPreference.VEG) {
            return cooked == FoodPreference.NON_VEG || cooked == FoodPreference.EGGETARIAN;
        }
        if (f == FoodPreference.EGGETARIAN) {
            return cooked == FoodPreference.NON_VEG;
        }
        return false;
    }

    private static CategoryResult kitchenResult(Habits a, Habits b) {
        int total = 0;
        List<Moment> examples = new ArrayList<>();
        for (Habits[] pair : new Habits[][] {{a, b}, {b, a}}) {
            Habits cook = pair[0];
            Habits other = pair[1];
            if (cook.food() != null && other.food() != null && minds(other.food(), cook.food())) {
                int days = nonVegDays(cook.food());
                total += days;
                examples.add(new Moment((cook.food() == FoodPreference.EGGETARIAN ? "Tue, Fri" : "Tue, Fri, Sun") + " 20:00",
                        cook.name() + " cooks " + (cook.food() == FoodPreference.EGGETARIAN ? "eggs" : "meat or fish") + "; "
                                + other.name() + " is " + (other.food() == FoodPreference.VEGAN ? "vegan" : other.food() == FoodPreference.VEG ? "vegetarian" : "eggetarian") + "."));
            }
        }
        String explanation = total == 0 ? (a.food() == null || b.food() == null ? "At least one of you did not say what you eat."
                : "Your food habits do not clash in a shared kitchen.") : "One of you cooks food the other does not eat.";
        return result(Category.KITCHEN, total, "dinners a week with food the other does not eat", examples, explanation,
                "Separate shelf, utensils and vessels for non-vegetarian food; wash them straight away and keep the kitchen aired.");
    }

    private static CategoryResult smokingResult(Habits a, Habits b) {
        int total = 0;
        List<Moment> examples = new ArrayList<>();
        for (Habits[] pair : new Habits[][] {{a, b}, {b, a}}) {
            Habits smoker = pair[0];
            Habits other = pair[1];
            if (other.smoking() == Smoking.NON_SMOKER && smoker.smoking() == Smoking.SMOKER) {
                total += other.cannotLiveWithSmoker() ? 7 : 5;
                examples.add(new Moment("Every evening", smoker.name() + " smokes indoors; " + other.name() + " does not smoke."));
            } else if (other.smoking() == Smoking.NON_SMOKER && smoker.smoking() == Smoking.OUTDOOR_SMOKER) {
                total += other.cannotLiveWithSmoker() ? 2 : 1;
                examples.add(new Moment("Now and then", smoker.name() + " smokes outside; the smell can come in on clothes."));
            }
        }
        return result(Category.SMOKING, total, "clash points a week", examples,
                total == 0 ? "No smoking clash." : "One of you smokes and the other does not.",
                "No smoking inside the flat or on the balcony; smoke only outside the building.");
    }
}
