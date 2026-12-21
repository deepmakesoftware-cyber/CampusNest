package com.campusnest.listing;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.campusnest.auth.AppUserPrincipal;
import com.campusnest.listing.AssistedListingService.AssistedSummary;
import com.campusnest.listing.ListingDtos.ListingDetail;
import com.campusnest.listing.ListingDtos.ListingRequest;
import com.campusnest.moderation.CleanLanguage;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** B7: admin-only (the /admin/** rule in SecurityConfig). The same paths as the owner's editor, minus submit. */
@RestController
@RequestMapping("/api/v1/admin/assisted-listings")
public class AssistedListingController {

    private final AssistedListingService assisted;

    public AssistedListingController(AssistedListingService assisted) {
        this.assisted = assisted;
    }

    public record CreateRequest(
            @NotBlank @Size(min = 2, max = 60) @CleanLanguage(area = "display name") String ownerName,
            @NotBlank @Email @Size(max = 254) String ownerEmail,
            @Pattern(regexp = "^$|^\\+?[0-9][0-9 -]{6,18}$", message = "must be a valid phone number") String ownerPhone,
            @NotBlank @Size(min = 5, max = 120) @CleanLanguage(area = "listing") String title,
            @NotBlank @Size(max = 300) String consentNote,
            @AssertTrue(message = "the owner must have agreed") boolean ownerAgreed) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssistedSummary create(@AuthenticationPrincipal AppUserPrincipal me, @Valid @RequestBody CreateRequest r) {
        return assisted.create(me.getId(), r.ownerName().trim(), r.ownerEmail(), r.ownerPhone(), r.title(), r.consentNote());
    }

    @GetMapping
    public List<AssistedSummary> list() {
        return assisted.list();
    }

    @GetMapping("/{id}")
    public ListingDetail get(@PathVariable Long id) {
        return assisted.get(id);
    }

    @PutMapping("/{id}")
    public ListingDetail update(@PathVariable Long id, @Valid @RequestBody ListingRequest request) {
        return assisted.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        assisted.delete(id);
    }

    @PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ListingDetail addImage(@PathVariable Long id, @RequestParam("file") MultipartFile file) throws IOException {
        return assisted.addImage(id, file.getBytes());
    }

    @DeleteMapping("/{id}/images/{imageId}")
    public ListingDetail deleteImage(@PathVariable Long id, @PathVariable Long imageId) {
        return assisted.deleteImage(id, imageId);
    }
}
