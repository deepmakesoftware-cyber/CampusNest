package com.campusnest.recommendation;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.college.College;
import com.campusnest.common.Dates;
import com.campusnest.common.error.ApiException;
import com.campusnest.common.geo.GeoDistance;
import com.campusnest.commute.CommuteEstimate;
import com.campusnest.commute.CommuteService;
import com.campusnest.commute.TravelMode;
import com.campusnest.listing.Listing;
import com.campusnest.listing.ListingRepository;
import com.campusnest.listing.ListingTypes.RoomType;
import com.campusnest.listing.PublicListingService;
import com.campusnest.listing.RoomOption;
import com.campusnest.recommendation.GapStayPlanner.Candidate;
import com.campusnest.recommendation.GapStayPlanner.Option;
import com.campusnest.student.StudentProfile;
import com.campusnest.student.StudentProfileRepository;

/** B15: where to stay between arriving in Mumbai and the day a bed in the chosen place is free. */
@Service
public class GapStayService {

    static final int MAX_NIGHTS = 90;

    private final StudentProfileRepository profiles;
    private final ListingRepository listings;
    private final CommuteService commute;

    public GapStayService(StudentProfileRepository profiles, ListingRepository listings, CommuteService commute) {
        this.profiles = profiles;
        this.listings = listings;
        this.commute = commute;
    }

    /**
     * @param listingId optional: the place the student is waiting for
     * @param roomId    optional: its room type; by default the first full room with a "next free" date
     * @param arriveOn  optional: defaults to today
     * @param moveInOn  optional when the target room has a "next free" date (that date is used)
     */
    @Transactional(readOnly = true)
    public GapStayPlan plan(Long studentId, Long listingId, Long roomId, LocalDate arriveOn, LocalDate moveInOn) {
        StudentProfile profile = profiles.findById(studentId)
                .orElseThrow(() -> ApiException.notFound("PROFILE_NOT_FOUND", "Student profile not found."));
        College college = profile.getCollege();
        if (college == null) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLEGE_REQUIRED",
                    "Choose your college in your profile first, so we can estimate your commute.");
        }
        LocalDate today = Dates.today();
        LocalDate arrive = arriveOn == null ? today : arriveOn;

        Listing target = null;
        RoomOption targetRoom = null;
        if (listingId != null) {
            target = listings.findById(listingId).filter(PublicListingService::isVisible)
                    .orElseThrow(() -> ApiException.notFound("LISTING_NOT_FOUND", "Listing not found."));
            targetRoom = chooseRoom(target, roomId);
        }
        TargetView targetView = target == null ? null : new TargetView(target.getId(), target.getTitle(),
                target.getLocality(), targetRoom.getId(), targetRoom.getRoomType(), targetRoom.getBedsAvailable(),
                targetRoom.getNextFreeOn());
        if (targetRoom != null && targetRoom.getBedsAvailable() > 0) {
            return new GapStayPlan(arrive, null, 0, targetView, true, List.of(), Map.of(), college.getShortName());
        }

        LocalDate moveIn = moveInOn != null ? moveInOn : (targetRoom == null ? null : targetRoom.getNextFreeOn());
        if (moveIn == null) {
            throw invalid("moveInOn", "Enter the date you can move in (ask the owner when a bed will be free).");
        }
        if (arrive.isBefore(today)) {
            throw invalid("arriveOn", "The arrival date cannot be in the past.");
        }
        long nights = ChronoUnit.DAYS.between(arrive, moveIn);
        if (nights < 1) {
            throw invalid("moveInOn", "The move-in date must be after the arrival date.");
        }
        if (nights > MAX_NIGHTS) {
            throw invalid("moveInOn", "Gap stays can be planned for up to " + MAX_NIGHTS
                    + " nights. For longer, look for a monthly room in Recommendations.");
        }

        Listing waitingFor = target;
        CommuteService.Context ctx = commute.context();
        List<Candidate> candidates = listings.findVisibleToStudents().stream()
                .filter(l -> l.getShortStayNightlyRate() != null)
                .map(l -> candidate(l, waitingFor, college, ctx))
                .toList();
        GapStayPlanner.Plan plan = GapStayPlanner.plan((int) nights, profile.getGender(), candidates);
        return new GapStayPlan(arrive, moveIn, (int) nights, targetView, false, plan.options(), plan.excludedByReason(),
                college.getShortName());
    }

    private static RoomOption chooseRoom(Listing l, Long roomId) {
        if (roomId != null) {
            return l.getRooms().stream().filter(r -> r.getId().equals(roomId)).findFirst()
                    .orElseThrow(() -> ApiException.notFound("ROOM_NOT_FOUND", "That room is not part of this listing."));
        }
        return l.getRooms().stream()
                .filter(r -> r.getBedsAvailable() == 0)
                .min(Comparator.comparing((RoomOption r) -> r.getNextFreeOn() == null ? LocalDate.MAX : r.getNextFreeOn()))
                .or(() -> l.getRooms().stream().findFirst())
                .orElseThrow(() -> ApiException.notFound("ROOM_NOT_FOUND", "This listing has no rooms."));
    }

    private Candidate candidate(Listing l, Listing target, College college, CommuteService.Context ctx) {
        List<RoomType> free = l.getRooms().stream().filter(r -> r.getBedsAvailable() > 0)
                .map(RoomOption::getRoomType).distinct().toList();
        CommuteEstimate c = commute.estimate(ctx, l, college, TravelMode.ANY);
        Double km = null;
        if (target != null && target.getLatitude() != null && l.getLatitude() != null) {
            km = l.getId().equals(target.getId()) ? 0.0 : GeoDistance.rounded(GeoDistance.kilometres(
                    l.getLatitude(), l.getLongitude(), target.getLatitude(), target.getLongitude()));
        }
        return new Candidate(l.getId(), l.getTitle(), l.getLocality(), l.getGenderPolicy(), l.getShortStayNightlyRate(),
                l.getShortStayMinNights(), free, c == null ? null : c.minutes(), c == null ? null : c.method(), km,
                l.isSampleData());
    }

    private static ApiException invalid(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message, Map.of(field, message));
    }

    // ---------------- DTOs ----------------

    /** The place the student is waiting for, and its room. */
    public record TargetView(Long listingId, String title, String locality, Long roomId, RoomType roomType,
            int bedsAvailable, LocalDate nextFreeOn) {
    }

    /** noGapNeeded: the chosen room has a free bed now, so there is nothing to plan. */
    public record GapStayPlan(LocalDate arriveOn, LocalDate moveInOn, int nights, TargetView target, boolean noGapNeeded,
            List<Option> options, Map<String, Integer> excludedByReason, String collegeShortName) {
    }
}
