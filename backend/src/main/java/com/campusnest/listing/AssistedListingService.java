package com.campusnest.listing;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.auth.AccountEmailService;
import com.campusnest.auth.AccountService;
import com.campusnest.auth.AccountService.AssistedOwner;
import com.campusnest.auth.UserAccount;
import com.campusnest.auth.UserAccountRepository;
import com.campusnest.common.error.ApiException;
import com.campusnest.listing.ListingDtos.ListingDetail;
import com.campusnest.listing.ListingDtos.ListingRequest;

/**
 * B7: CampusNest staff prepare a listing for an owner who is not comfortable doing it themselves (for example
 * over a phone call). Rules:
 * - Staff must record the owner's agreement; the owner gets an email (with a set-password link if CampusNest
 *   had to create their account).
 * - Staff may edit only listings they prepared, and only while they are drafts or sent back for changes.
 * - Staff can NOT submit: only the owner can send the listing for review. That click is the owner's consent.
 * Every edit goes through OwnerListingService with the owner's id, so the same checks apply.
 */
@Service
public class AssistedListingService {

    private final AccountService accounts;
    private final AccountEmailService accountEmails;
    private final UserAccountRepository users;
    private final ListingRepository listings;
    private final ListingLifecycleService lifecycle;
    private final ListingViewMapper mapper;
    private final OwnerListingService owners;

    public AssistedListingService(AccountService accounts, AccountEmailService accountEmails, UserAccountRepository users,
            ListingRepository listings, ListingLifecycleService lifecycle, ListingViewMapper mapper,
            OwnerListingService owners) {
        this.accounts = accounts;
        this.accountEmails = accountEmails;
        this.users = users;
        this.listings = listings;
        this.lifecycle = lifecycle;
        this.mapper = mapper;
        this.owners = owners;
    }

    public record AssistedSummary(Long id, String title, ListingStatus status, String ownerName, String ownerEmail,
            Instant preparedAt, String preparedBy, String consentNote, boolean staffCanEdit) {
    }

    @Transactional
    public AssistedSummary create(Long staffId, String ownerName, String ownerEmail, String ownerPhone, String title,
            String consentNote) {
        AssistedOwner owner = accounts.findOrCreateOwner(ownerEmail, ownerName, ownerPhone);
        UserAccount staff = users.getReferenceById(staffId);
        Listing listing = new Listing(owner.user(), title);
        listing.markAssisted(staff, consentNote);
        listings.save(listing);
        lifecycle.recordCreated(listing, staff);
        accountEmails.sendAssistedListing(owner.user(), owner.created(), listing.getTitle(), listing.getId());
        return summary(listing);
    }

    @Transactional(readOnly = true)
    public List<AssistedSummary> list() {
        return listings.findByAssistedAtIsNotNullOrderByAssistedAtDesc().stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public ListingDetail get(Long listingId) {
        return mapper.toDetail(loadAssisted(listingId, false));
    }

    @Transactional
    public ListingDetail update(Long listingId, ListingRequest request) {
        return owners.update(ownerOf(listingId), listingId, request);
    }

    @Transactional
    public ListingDetail addImage(Long listingId, byte[] fileBytes) {
        return owners.addImage(ownerOf(listingId), listingId, fileBytes);
    }

    @Transactional
    public ListingDetail deleteImage(Long listingId, Long imageId) {
        return owners.deleteImage(ownerOf(listingId), listingId, imageId);
    }

    @Transactional
    public void delete(Long listingId) {
        owners.delete(ownerOf(listingId), listingId);
    }

    /** The owner's id, once we know staff may change this listing. */
    private Long ownerOf(Long listingId) {
        return loadAssisted(listingId, true).getOwner().getId();
    }

    private Listing loadAssisted(Long listingId, boolean forChange) {
        Listing l = listings.findById(listingId).filter(Listing::isAssisted)
                .orElseThrow(() -> ApiException.notFound("LISTING_NOT_FOUND", "Listing not found."));
        if (forChange && !staffCanEdit(l)) {
            throw ApiException.conflict("OWNER_IN_CHARGE",
                    "The owner has submitted this listing, so only the owner can change it now.");
        }
        return l;
    }

    private static boolean staffCanEdit(Listing l) {
        return l.getStatus() == ListingStatus.DRAFT || l.getStatus() == ListingStatus.CHANGES_REQUESTED;
    }

    private AssistedSummary summary(Listing l) {
        UserAccount o = l.getOwner();
        return new AssistedSummary(l.getId(), l.getTitle(), l.getStatus(), o.getDisplayName(), o.getEmail(),
                l.getAssistedAt(), l.getAssistedBy() == null ? null : l.getAssistedBy().getDisplayName(),
                l.getAssistedConsentNote(), staffCanEdit(l));
    }
}
