package com.campusnest.roommate;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import com.campusnest.student.StudentPreferences;
import com.campusnest.roommate.RoommateTypes.SleepSchedule;
import com.campusnest.roommate.RoommateTypes.Smoking;
import com.campusnest.roommate.RoommateTypes.StudyEnvironment;

/** Conservative shared rules. No private individual budgets appear in the document. */
final class AgreementCompiler {
    private AgreementCompiler() {}

    static String compile(List<RoommateProfile> people, List<StudentPreferences> budgets) {
        int n = people.size();
        boolean early = people.stream().anyMatch(p -> p.getSleepSchedule() == SleepSchedule.EARLY);
        boolean late = people.stream().anyMatch(p -> p.getSleepSchedule() == SleepSchedule.LATE);
        boolean quiet = people.stream().anyMatch(p -> p.getStudyEnvironment() == StudyEnvironment.QUIET);
        int cleaning = people.stream().mapToInt(RoommateProfile::getCleanliness).max().orElseThrow();
        int guests = people.stream().mapToInt(RoommateProfile::getGuests).min().orElseThrow();
        int low = people.stream().mapToInt(RoommateProfile::getBudgetMin).max().orElseThrow();
        int high = people.stream().mapToInt(RoommateProfile::getBudgetMax).min().orElseThrow();
        boolean smokeFree = people.stream().anyMatch(p -> p.isCannotLiveWithSmoker() || p.getSmoking() == Smoking.NON_SMOKER);
        boolean noPets = people.stream().anyMatch(p -> Boolean.FALSE.equals(p.getPetsAllowed()));
        boolean petsWelcome = people.stream().allMatch(p -> Boolean.TRUE.equals(p.getPetsAllowed()));
        String order = people.stream().map(p -> p.getUser().getDisplayName().replaceAll("[\\p{Cc}\\p{Zl}\\p{Zp}|]", " "))
                .collect(Collectors.joining(" → "));
        var estimates = budgets.stream().map(StudentPreferences::getMonthlyBills).filter(Objects::nonNull).toList();
        String bills = estimates.size() == n
                ? " Use ₹" + Math.round(estimates.stream().mapToInt(Integer::intValue).average().orElseThrow())
                    + " per person as a monthly utility estimate, then settle actual invoices."
                : " Review actual utility invoices each month.";
        return String.join("\n",
                "Quiet hours|Keep shared areas quiet from " + (early ? "10 pm" : "11 pm") + " to " + (late ? "8 am" : "7 am")
                        + "." + (quiet ? " Use headphones during study sessions." : " Agree on study times together."),
                "Cleaning|Clean up after yourself daily. Deep clean " + (cleaning >= 4 ? "twice a week" : "once a week")
                        + ". Rotate responsibility every Monday in this order — " + order + ".",
                "Guests|" + (guests <= 2 ? "Ask everyone before inviting visitors." : "Notify everyone before visitors arrive.")
                        + " Overnight stays require unanimous approval.",
                "Rent and bills|Each roommate pays 1/" + n + " of rent and shared utility invoices by the due date. "
                        + (low <= high ? "Choose a home costing ₹" + low + "–₹" + high + " per person in monthly rent."
                        : "Agree on an affordable rent together before committing.") + bills + " Share receipts before collecting payment.",
                "Smoking|" + (smokeFree ? "Keep the home and shared entrances smoke-free." : "Keep all indoor areas smoke-free."),
                "Pets|" + (noPets ? "Keep the home pet-free." : petsWelcome
                        ? "Pets are welcome with property approval. The pet owner handles care and costs."
                        : "Get everyone's consent and property approval before bringing a pet home."));
    }
}
