package com.campusnest.agreement;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import com.campusnest.roommate.ConflictSimulator;
import com.campusnest.roommate.ConflictSimulator.Category;
import com.campusnest.roommate.ConflictSimulator.CategoryResult;
import com.campusnest.roommate.ConflictSimulator.Habits;
import com.campusnest.roommate.ConflictSimulator.Risk;
import com.campusnest.roommate.RoommateTypes.FoodPreference;
import com.campusnest.roommate.RoommateTypes.SleepSchedule;
import com.campusnest.roommate.RoommateTypes.Smoking;
import com.campusnest.roommate.RoommateTypes.StudyEnvironment;

/**
 * B18 roommate agreement compiler. Pure, no Spring.
 *
 * Writes house rules from everyone's roommate profile. Where the parties already agree, the clause states what they
 * share. Where they differ, the clause proposes a compromise and is marked "discuss" if the conflict simulator
 * ({@link ConflictSimulator}) rates that category MEDIUM or HIGH for any pair of parties. Every clause says what it
 * was based on, so nobody has to guess why it is there.
 */
public final class AgreementCompiler {

    private static final NumberFormat INR = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));

    public enum ClauseCategory {
        RENT,
        QUIET_HOURS,
        STUDY,
        GUESTS,
        CLEANING,
        KITCHEN,
        SMOKING,
        MORNING,
        BELONGINGS,
        SAFETY,
        MOVING_OUT,
        DISAGREEMENTS,
        CUSTOM
    }

    public record Party(Habits habits, int budgetMin, int budgetMax) {

        String name() {
            return habits.name();
        }
    }

    public record Clause(ClauseCategory category, String title, String text, String basis, boolean needsDiscussion) {
    }

    private AgreementCompiler() {
    }

    public static List<Clause> compile(List<Party> parties, Integer rentPerPerson) {
        if (parties.size() < 2) {
            throw new IllegalArgumentException("An agreement needs at least two people.");
        }
        Map<Category, Risk> worst = worstRisks(parties);
        List<Clause> clauses = new ArrayList<>();
        clauses.add(rent(parties, rentPerPerson));
        clauses.add(quietHours(parties, worst.get(Category.SLEEP)));
        clauses.add(study(parties, worst.get(Category.STUDY)));
        clauses.add(guests(parties, worst.get(Category.GUESTS)));
        clauses.add(cleaning(parties, worst.get(Category.CLEANING)));
        clauses.add(kitchen(parties, worst.get(Category.KITCHEN)));
        clauses.add(smoking(parties, worst.get(Category.SMOKING)));
        if (worst.get(Category.MORNING) != Risk.NONE) {
            clauses.add(morning(parties));
        }
        clauses.add(new Clause(ClauseCategory.BELONGINGS, "Belongings and privacy",
                "Ask before borrowing anything. Food with a name on it is not shared. Nobody goes through another person's"
                        + " things, or into their space when they are out, without asking.",
                null, false));
        clauses.add(new Clause(ClauseCategory.SAFETY, "Keys and safety",
                "Lock the door when you are the last one out. Do not copy or lend keys. Share one emergency contact with"
                        + " each other, and tell the others if you will be away overnight.",
                null, false));
        clauses.add(new Clause(ClauseCategory.MOVING_OUT, "Moving out",
                "Give the others at least 30 days' notice before moving out. Your share of the rent and bills continues"
                        + " until then, unless someone takes your place sooner with the owner's permission.",
                null, false));
        clauses.add(new Clause(ClauseCategory.DISAGREEMENTS, "When something bothers you",
                "Say so within a few days, in person and calmly, rather than letting it build up. Look at this agreement"
                        + " together again after the first month and change what is not working.",
                null, false));
        return clauses;
    }

    /** The highest risk in each category over every pair of parties. */
    static Map<Category, Risk> worstRisks(List<Party> parties) {
        Map<Category, Risk> worst = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            worst.put(c, Risk.NONE);
        }
        for (int i = 0; i < parties.size(); i++) {
            for (int j = i + 1; j < parties.size(); j++) {
                for (CategoryResult r : ConflictSimulator.simulate(parties.get(i).habits(), parties.get(j).habits()).categories()) {
                    worst.merge(r.category(), r.risk(), (a, b) -> a.compareTo(b) >= 0 ? a : b);
                }
            }
        }
        return worst;
    }

    private static boolean discuss(Risk r) {
        return r == Risk.MEDIUM || r == Risk.HIGH;
    }

    static String names(List<String> names) {
        if (names.size() <= 1) {
            return String.join("", names);
        }
        return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
    }

    private static String rupees(int amount) {
        return "₹" + INR.format(amount);
    }

    static String clock(int hoursAfterMidnight) {
        return String.format("%02d:00", hoursAfterMidnight % 24);
    }

    // ---------------- clauses ----------------

    private static Clause rent(List<Party> parties, Integer rentPerPerson) {
        String budgets = parties.stream().map(p -> p.name() + " " + rupees(p.budgetMin()) + "–" + rupees(p.budgetMax()))
                .collect(Collectors.joining("; "));
        String bills = " Electricity, internet, gas and other shared bills are split equally and settled by the 10th; whoever"
                + " pays a bill shares a photo of it with everyone.";
        if (rentPerPerson == null) {
            return new Clause(ClauseCategory.RENT, "Rent and bills",
                    "Rent is split equally (or by room size, if the rooms differ) and each person pays their share to the"
                            + " owner by the 5th of every month." + bills,
                    "Budgets: " + budgets + ".", true);
        }
        List<String> over = parties.stream().filter(p -> rentPerPerson > p.budgetMax()).map(Party::name).toList();
        return new Clause(ClauseCategory.RENT, "Rent and bills",
                "Rent is " + rupees(rentPerPerson) + " per person per month, paid to the owner by the 5th of every month." + bills,
                "Budgets: " + budgets + "." + (over.isEmpty() ? "" : " The rent is above " + names(over) + "'s budget."),
                !over.isEmpty());
    }

    private static Clause quietHours(List<Party> parties, Risk risk) {
        Party earliest = parties.stream().min(Comparator.comparingInt(p -> ConflictSimulator.baseBed(p.habits().sleep()))).orElseThrow();
        Party latest = parties.stream().max(Comparator.comparingInt(p -> ConflictSimulator.baseWake(p.habits().sleep()))).orElseThrow();
        int from = ConflictSimulator.baseBed(earliest.habits().sleep());
        int until = ConflictSimulator.baseWake(latest.habits().sleep());
        boolean same = parties.stream().map(p -> p.habits().sleep()).distinct().count() == 1;
        String text = "Quiet hours are " + clock(from) + " to " + clock(until) + " (an hour later at weekends): no music,"
                + " speaker calls or loud talking, headphones on, and a small lamp instead of the main light.";
        if (!same) {
            text += " Whoever is up late keeps calls and noise outside the room; whoever is up early gets ready quietly.";
        }
        String basis = same ? "Everyone keeps similar hours (" + label(earliest.habits().sleep()) + ")."
                : parties.stream().map(p -> p.name() + " " + label(p.habits().sleep())).collect(Collectors.joining("; ")) + ".";
        return new Clause(ClauseCategory.QUIET_HOURS, "Quiet hours", text, basis, discuss(risk));
    }

    private static String label(SleepSchedule s) {
        return switch (s) {
            case EARLY -> "sleeps early";
            case REGULAR -> "sleeps around midnight";
            case LATE -> "sleeps late";
        };
    }

    private static Clause study(List<Party> parties, Risk risk) {
        List<String> quiet = parties.stream().filter(p -> p.habits().study() == StudyEnvironment.QUIET).map(Party::name).toList();
        String basis = parties.stream().map(p -> p.name() + " " + switch (p.habits().study()) {
            case QUIET -> "studies in silence";
            case MODERATE -> "is fine with some noise";
            case LIVELY -> "likes music while studying";
        }).collect(Collectors.joining("; ")) + ".";
        if (quiet.isEmpty()) {
            return new Clause(ClauseCategory.STUDY, "Study time",
                    "Some noise while studying is fine. Anyone can ask for quiet before an exam or deadline, and the others"
                            + " then use headphones and take calls outside.",
                    basis, false);
        }
        return new Clause(ClauseCategory.STUDY, "Study time",
                "Quiet study time is 19:00–21:00 on weekdays: music only with headphones, calls outside the room, and no"
                        + " guests until 21:00. Before exams, quiet time extends on request.",
                basis, discuss(risk));
    }

    private static Clause guests(List<Party> parties, Risk risk) {
        int fewest = parties.stream().mapToInt(p -> evenings(p.habits().guests())).min().orElse(0);
        int evenings = Math.max(1, fewest + 1);
        String basis = parties.stream().map(p -> p.name() + " " + evenings(p.habits().guests()) + " a week")
                .collect(Collectors.joining("; "));
        return new Clause(ClauseCategory.GUESTS, "Guests",
                "Guests at most " + evenings + " evening" + (evenings == 1 ? "" : "s") + " a week, out by 22:00 (23:00 on"
                        + " Friday and Saturday). Tell the others at least a day ahead. Overnight guests only if everyone"
                        + " agrees each time.",
                "Guest evenings each person expects: " + basis + ".", discuss(risk));
    }

    /** Same mapping as the conflict simulator's guest scale. */
    static int evenings(int guests) {
        return switch (guests) {
            case 1 -> 0;
            case 2 -> 1;
            case 3 -> 2;
            case 4 -> 3;
            default -> 5;
        };
    }

    private static Clause cleaning(List<Party> parties, Risk risk) {
        Party tidiest = parties.stream().max(Comparator.comparingInt(p -> p.habits().cleanliness())).orElseThrow();
        String basis = "Tidiness: " + parties.stream().map(p -> p.name() + " " + p.habits().cleanliness() + "/5")
                .collect(Collectors.joining("; ")) + ".";
        return new Clause(ClauseCategory.CLEANING, "Cleaning",
                "A weekly rota, changing every Monday: sweeping and mopping, bathroom, kitchen, and taking out the rubbish."
                        + " Dishes are washed the same night. Shared areas are kept to " + tidiest.name() + "'s standard ("
                        + tidiest.habits().cleanliness() + "/5); your own space is up to you.",
                basis, discuss(risk));
    }

    private static boolean eatsMeatOrEggs(FoodPreference f) {
        return f == FoodPreference.NON_VEG || f == FoodPreference.EGGETARIAN;
    }

    private static boolean vegetarian(FoodPreference f) {
        return f == FoodPreference.VEG || f == FoodPreference.VEGAN;
    }

    private static Clause kitchen(List<Party> parties, Risk risk) {
        List<String> veg = parties.stream().filter(p -> p.habits().food() != null && vegetarian(p.habits().food())).map(Party::name).toList();
        List<String> nonVeg = parties.stream().filter(p -> p.habits().food() != null && eatsMeatOrEggs(p.habits().food())).map(Party::name).toList();
        String basis = parties.stream().map(p -> p.name() + " " + (p.habits().food() == null ? "did not say" : switch (p.habits().food()) {
            case VEG -> "vegetarian";
            case EGGETARIAN -> "eggetarian";
            case NON_VEG -> "non-vegetarian";
            case VEGAN -> "vegan";
            case NO_PREFERENCE -> "no preference";
        })).collect(Collectors.joining("; ")) + ".";
        if (veg.isEmpty() || nonVeg.isEmpty()) {
            return new Clause(ClauseCategory.KITCHEN, "Kitchen",
                    "The kitchen is shared. Clean up straight after cooking. Groceries bought for everyone are split equally;"
                            + " anything else is yours.",
                    basis, false);
        }
        return new Clause(ClauseCategory.KITCHEN, "Kitchen",
                "Separate shelf, utensils and vessels for non-vegetarian food (including eggs), washed straight away."
                        + " " + names(veg) + "'s utensils are never used for meat, fish or eggs. Keep the kitchen aired after cooking.",
                basis, discuss(risk));
    }

    private static Clause smoking(List<Party> parties, Risk risk) {
        List<String> smokers = parties.stream().filter(p -> p.habits().smoking() != Smoking.NON_SMOKER).map(Party::name).toList();
        boolean strict = parties.stream().anyMatch(p -> p.habits().cannotLiveWithSmoker());
        if (smokers.isEmpty()) {
            return new Clause(ClauseCategory.SMOKING, "Smoking",
                    "This is a smoke-free home: no smoking or vaping inside, on the balcony or at the door.",
                    "Nobody smokes.", false);
        }
        return new Clause(ClauseCategory.SMOKING, "Smoking",
                "No smoking or vaping inside the flat, on the balcony or at the door; only outside the building"
                        + (strict ? ", away from the entrance. Smoke-smelling clothes stay out of the shared room." : "."),
                names(smokers) + (smokers.size() == 1 ? " smokes" : " smoke") + (strict ? "; someone cannot live with a smoker." : "."),
                discuss(risk));
    }

    private static Clause morning(List<Party> parties) {
        List<Party> byWake = parties.stream().sorted(Comparator.comparingInt(p -> ConflictSimulator.baseWake(p.habits().sleep()))).toList();
        return new Clause(ClauseCategory.MORNING, "Mornings",
                "On weekdays the bathroom goes in 20-minute slots in this order: " + names(byWake.stream().map(Party::name).toList())
                        + ". The order moves along by one every week.",
                "Some of you get up at the same time on weekdays.", false);
    }
}
