package com.campusnest.recovery;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.common.error.ApiException;
import com.campusnest.common.geo.GeoDistance;
import com.campusnest.engagement.Enquiry;
import com.campusnest.engagement.EnquiryRepository;
import com.campusnest.engagement.EnquiryService;
import com.campusnest.engagement.EnquiryService.StartEnquiryRequest;
import com.campusnest.engagement.SavedListing;
import com.campusnest.engagement.SavedListingRepository;
import com.campusnest.listing.Listing;
import com.campusnest.listing.ListingCharge;
import com.campusnest.listing.ListingRepository;
import com.campusnest.listing.ListingStatus;
import com.campusnest.listing.ListingStatusChange;
import com.campusnest.listing.ListingStatusChangeRepository;
import com.campusnest.listing.ListingTypes.ChargeFrequency;
import com.campusnest.listing.PublicListingService;
import com.campusnest.listing.RoomOption;
import com.campusnest.recommendation.RecommendationService;
import com.campusnest.recommendation.RecommendationService.RecommendedListing;

/**
 * B16 accommodation failure recovery: noticing when a place the student was counting on falls through, and getting
 * them to a replacement quickly.
 *
 * - Alerts: listings the student saved or enquired about that are now full or no longer listed. Why a listing was
 *   taken down (e.g. suspended) is not revealed, only that it is no longer listed.
 * - Alternatives: the student's own recommendations (same eligibility and scoring), each with its distance from the
 *   place that fell through and the monthly-cost difference, so "something like it, nearby" is easy to pick.
 * - Urgent messages: one message to up to five owners at once, through the normal enquiry rules (daily limit,
 *   language check).
 */
@Service
public class RecoveryService {

    static final int MAX_URGENT_MESSAGES = 5;

    private final SavedListingRepository saved;
    private final EnquiryRepository enquiries;
    private final EnquiryService enquiryService;
    private final ListingRepository listings;
    private final ListingStatusChangeRepository history;
    private final RecoveryDismissalRepository dismissals;
    private final RecommendationService recommendations;

    public RecoveryService(SavedListingRepository saved, EnquiryRepository enquiries, EnquiryService enquiryService,
            ListingRepository listings, ListingStatusChangeRepository history, RecoveryDismissalRepository dismissals,
            RecommendationService recommendations) {
        this.saved = saved;
        this.enquiries = enquiries;
        this.enquiryService = enquiryService;
        this.listings = listings;
        this.history = history;
        this.dismissals = dismissals;
        this.recommendations = recommendations;
    }

    // ---------------- alerts ----------------

    @Transactional(readOnly = true)
    public List<Alert> alerts(Long studentId) {
        Map<Long, Instant> dismissedAt = dismissals.findByIdStudentId(studentId).stream()
                .collect(Collectors.toMap(d -> d.getId().listingId(), RecoveryDismissal::getDismissedAt));
        List<Alert> out = new ArrayList<>();
        for (Map.Entry<Long, Interest> e : interests(studentId).entrySet()) {
            Listing l = e.getValue().listing();
            Alert.Kind kind = !PublicListingService.isVisible(l) ? Alert.Kind.NO_LONGER_LISTED
                    : l.getStatus() == ListingStatus.PUBLISHED_UNAVAILABLE ? Alert.Kind.FULL : null;
            if (kind == null) {
                continue;
            }
            Instant since = lastChange(l);
            Instant dismissed = dismissedAt.get(l.getId());
            if (dismissed != null && (since == null || !since.isAfter(dismissed))) {
                continue;
            }
            LocalDate nextFree = kind == Alert.Kind.FULL ? l.getRooms().stream().map(RoomOption::getNextFreeOn)
                    .filter(Objects::nonNull).min(Comparator.naturalOrder()).orElse(null) : null;
            out.add(new Alert(l.getId(), l.getTitle(), l.getLocality(), kind, since, e.getValue().saved(),
                    e.getValue().enquiryId(), nextFree));
        }
        out.sort(Comparator.comparing((Alert a) -> a.since() == null ? Instant.EPOCH : a.since()).reversed());
        return out;
    }

    @Transactional
    public void dismiss(Long studentId, Long listingId) {
        if (!interests(studentId).containsKey(listingId)) {
            throw ApiException.notFound("ALERT_NOT_FOUND", "No alert about this listing.");
        }
        dismissals.findById(new RecoveryDismissal.Key(studentId, listingId))
                .ifPresentOrElse(RecoveryDismissal::renew, () -> dismissals.save(new RecoveryDismissal(studentId, listingId)));
    }

    // ---------------- alternatives ----------------

    /**
     * Replacements for a place that fell through. failedListingId is optional; when given it must be visible or one
     * the student saved or enquired about (so hidden listings are not exposed to anyone else).
     */
    @Transactional(readOnly = true)
    public Alternatives alternatives(Long studentId, Long failedListingId) {
        Listing failed = null;
        if (failedListingId != null) {
            Interest interest = interests(studentId).get(failedListingId);
            failed = interest != null ? interest.listing()
                    : listings.findById(failedListingId).filter(PublicListingService::isVisible)
                            .orElseThrow(() -> ApiException.notFound("LISTING_NOT_FOUND", "Listing not found."));
        }
        Integer failedCost = failed == null ? null : cheapestMonthlyCost(failed);
        Set<Long> contacted = enquiries.findByStudentIdOrderByLastMessageAtDesc(studentId).stream()
                .map(e -> e.getListing().getId()).collect(Collectors.toSet());

        var recs = recommendations.recommend(studentId);
        Long failedId = failed == null ? null : failed.getId();
        List<RecommendedListing> items = recs.items().stream().filter(i -> !i.listingId().equals(failedId)).toList();
        Map<Long, Listing> byId = listings.findAllById(items.stream().map(RecommendedListing::listingId).toList())
                .stream().collect(Collectors.toMap(Listing::getId, Function.identity()));

        List<Alternative> out = new ArrayList<>();
        for (RecommendedListing item : items) {
            Listing l = byId.get(item.listingId());
            Double km = null;
            if (failed != null && failed.getLatitude() != null && l != null && l.getLatitude() != null) {
                km = GeoDistance.rounded(GeoDistance.kilometres(failed.getLatitude(), failed.getLongitude(),
                        l.getLatitude(), l.getLongitude()));
            }
            Integer cost = item.result().monthlyCost();
            out.add(new Alternative(item, km, failedCost == null || cost == null ? null : cost - failedCost,
                    contacted.contains(item.listingId()),
                    l != null && l.getShortStayNightlyRate() != null));
        }
        FailedView failedView = failed == null ? null : new FailedView(failed.getId(), failed.getTitle(),
                failed.getLocality(), failedCost, PublicListingService.isVisible(failed));
        return new Alternatives(failedView, out, recs.collegeShortName());
    }

    // ---------------- urgent messages ----------------

    /** Sends the same message to each listing's owner; one failure (e.g. the daily limit) does not stop the others. */
    public List<SendResult> sendUrgent(Long studentId, List<Long> listingIds, String message, boolean shareContact) {
        List<Long> ids = listingIds.stream().distinct().toList();
        if (ids.isEmpty() || ids.size() > MAX_URGENT_MESSAGES) {
            throw ApiException.badRequest("TOO_MANY_LISTINGS", "Choose 1 to " + MAX_URGENT_MESSAGES + " places to message.");
        }
        List<SendResult> results = new ArrayList<>();
        for (Long id : ids) {
            try {
                var thread = enquiryService.start(studentId, new StartEnquiryRequest(id, message, shareContact));
                results.add(new SendResult(id, thread.listingTitle(), true, thread.id(), null));
            } catch (ApiException e) {
                results.add(new SendResult(id, null, false, null, e.getMessage()));
            }
        }
        return results;
    }

    // ---------------- helpers ----------------

    private record Interest(Listing listing, boolean saved, Long enquiryId) {
    }

    /** Listings the student saved or asked about, keyed by listing id. */
    private Map<Long, Interest> interests(Long studentId) {
        Map<Long, Interest> out = new LinkedHashMap<>();
        for (SavedListing s : saved.findByStudentIdOrderByCreatedAtDesc(studentId)) {
            out.put(s.getListing().getId(), new Interest(s.getListing(), true, null));
        }
        for (Enquiry e : enquiries.findByStudentIdOrderByLastMessageAtDesc(studentId)) {
            Listing l = e.getListing();
            Interest before = out.get(l.getId());
            out.put(l.getId(), new Interest(l, before != null && before.saved(), e.getId()));
        }
        return out;
    }

    private Instant lastChange(Listing l) {
        List<ListingStatusChange> changes = history.findByListingIdOrderByIdAsc(l.getId());
        return changes.isEmpty() ? null : changes.get(changes.size() - 1).getCreatedAt();
    }

    private static Integer cheapestMonthlyCost(Listing l) {
        int bills = l.getCharges().stream()
                .filter(c -> c.isMandatory() && c.getFrequency() == ChargeFrequency.MONTHLY)
                .mapToInt(ListingCharge::getAmount).sum();
        return l.getRooms().stream().mapToInt(RoomOption::getMonthlyRent).min().stream().map(r -> r + bills).boxed()
                .findFirst().orElse(null);
    }

    // ---------------- DTOs ----------------

    public record Alert(Long listingId, String title, String locality, Kind kind, Instant since, boolean saved,
            Long enquiryId, LocalDate nextFreeOn) {

        public enum Kind {
            /** still listed, but no free beds */
            FULL,
            /** taken down, under review again, or the owner's account is inactive (the reason is not shown) */
            NO_LONGER_LISTED
        }
    }

    public record FailedView(Long listingId, String title, String locality, Integer monthlyCost, boolean stillListed) {
    }

    /** kmFromFailed / costDifference: null when there is no failed listing to compare with. */
    public record Alternative(RecommendedListing listing, Double kmFromFailed, Integer costDifference,
            boolean alreadyContacted, boolean takesShortStays) {
    }

    public record Alternatives(FailedView failed, List<Alternative> items, String collegeShortName) {
    }

    public record SendResult(Long listingId, String title, boolean sent, Long enquiryId, String error) {
    }
}
