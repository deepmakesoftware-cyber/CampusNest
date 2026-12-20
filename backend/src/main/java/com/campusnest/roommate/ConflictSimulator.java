package com.campusnest.roommate;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import com.campusnest.student.StudentPreferences;

/** Largest difference across the household, without exposing individual answers. */
final class ConflictSimulator {
    private ConflictSimulator() {}

    enum Severity { HIGH, MEDIUM, LOW, UNKNOWN }
    record Conflict(String key, String topic, Severity severity, String reason, String rule) {}

    private static Conflict compare(List<RoommateProfile> people, Function<RoommateProfile, Integer> value,
            int highGap, String key, String topic, String difference, String rule) {
        var stats = people.stream().map(value).filter(Objects::nonNull).mapToInt(Integer::intValue).summaryStatistics();
        int gap = stats.getCount() == 0 ? 0 : stats.getMax() - stats.getMin();
        boolean missing = stats.getCount() < people.size();
        Severity level = gap >= highGap ? Severity.HIGH : gap > 0 ? Severity.MEDIUM
                : missing ? Severity.UNKNOWN : Severity.LOW;
        String reason = gap > 0 ? difference : missing ? "Some preferences are missing. Discuss this before signing."
                : "Everyone selected the same preference. Review the rule if your routines change.";
        return new Conflict(key, topic, level, reason, rule);
    }

    static List<Conflict> simulate(List<RoommateProfile> people, List<StudentPreferences> budgets) {
        int low = people.stream().mapToInt(RoommateProfile::getBudgetMin).max().orElseThrow();
        int high = people.stream().mapToInt(RoommateProfile::getBudgetMax).min().orElseThrow();
        int lowestCeiling = people.stream().mapToInt(RoommateProfile::getBudgetMax).min().orElseThrow();
        int highestCeiling = people.stream().mapToInt(RoommateProfile::getBudgetMax).max().orElseThrow();
        var bills = budgets.stream().map(StudentPreferences::getMonthlyBills).filter(Objects::nonNull)
                .mapToInt(Integer::intValue).summaryStatistics();
        int gap = bills.getCount() < 2 ? 0 : bills.getMax() - bills.getMin();
        boolean tight = high - low < 500 || highestCeiling - lowestCeiling >= 2000;
        Severity level = low > high || gap >= 1000 ? Severity.HIGH : tight || gap >= 500 ? Severity.MEDIUM
                : bills.getCount() < people.size() ? Severity.UNKNOWN : Severity.LOW;
        String reason = low > high ? "There is no rent amount within everyone’s stated range."
                : gap >= 500 ? "Monthly utility estimates differ by at least ₹500. Shared expenses may surprise someone."
                : tight ? "Rent limits differ substantially or leave less than ₹500 of common flexibility."
                : level == Severity.UNKNOWN ? "Rent ranges overlap. Some monthly bills estimates are missing."
                : "Rent ranges overlap and monthly bills estimates are within ₹500 of each other.";
        return List.of(
                compare(people, p -> p.getSleepSchedule().ordinal(), 2, "sleep", "Sleep schedule",
                        "Different bedtimes can make lights and late arrivals disruptive.",
                        "Use a reading light and silent alarms when someone is asleep."),
                compare(people, RoommateProfile::getCleanliness, 3, "clean", "Cleanliness",
                        "Different tidiness standards can leave one person doing more chores.",
                        "Use a shared checklist for the kitchen and bathroom. Review unfinished tasks every Sunday."),
                compare(people, p -> p.getNoiseTolerance() != null ? p.getNoiseTolerance()
                        : 1 + 2 * p.getStudyEnvironment().ordinal(), 3, "noise", "Noise tolerance",
                        "Music or calls may interrupt study. Missing noise ratings use study preferences.",
                        "Use headphones in shared rooms and take long calls away from study areas."),
                compare(people, RoommateProfile::getGuests, 3, "guests", "Guest policy",
                        "Different visiting habits can reduce privacy and disrupt routines.",
                        "Give a day’s notice before inviting friends and agree on a departure time."),
                compare(people, RoommateProfile::getTemperature, 4, "ac", "AC and temperature",
                        "Different preferred temperatures can lead to thermostat changes and higher bills.",
                        "If AC is available, try 25°C with a timer for one week, then review comfort and cost together."),
                new Conflict("budget", "Rent and utilities", level, reason,
                        "Agree on a monthly spending ceiling together before committing to rent or adding a shared expense."),
                compare(people, RoommateProfile::getBillHabit, 2, "bills", "Bill payment habits",
                        "Different payment schedules can leave a roommate covering the whole invoice.",
                        "Post bills on receipt, remind everyone three days before payment and settle shares a day before the due date."));
    }
}
