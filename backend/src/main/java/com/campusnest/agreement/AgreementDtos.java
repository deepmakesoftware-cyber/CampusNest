package com.campusnest.agreement;

import java.time.Instant;
import java.util.List;

import com.campusnest.agreement.AgreementCompiler.ClauseCategory;
import com.campusnest.moderation.CleanLanguage;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class AgreementDtos {

    private AgreementDtos() {
    }

    /** Exactly one of the two: a roommate connection, or the student's own household. */
    public record CreateBody(Long withUserId, Long householdId) {
    }

    public record ClauseBody(@NotNull Integer revision,
            @NotBlank @Size(max = 80) @CleanLanguage(area = "agreement") String title,
            @NotBlank @Size(max = 600) @CleanLanguage(area = "agreement") String text,
            Boolean needsDiscussion) {
    }

    public record RevisionBody(@NotNull Integer revision) {
    }

    public record TitleBody(@NotNull Integer revision, @NotBlank @Size(min = 3, max = 100) @CleanLanguage(area = "agreement") String title) {
    }

    public record SignBody(@NotNull Integer revision, @NotBlank @Size(max = 100) String typedName,
            @NotNull Boolean consent, @NotBlank @Size(min = 64, max = 64) String textHash) {
    }

    public enum Status {
        /** Nobody has signed this version. */
        DRAFT,
        /** Some parties have signed this version. */
        SIGNING,
        /** Every party has signed this exact version. */
        SIGNED
    }

    /** {@code signed} is false for a party who has not signed this version yet. */
    public record PartyView(Long userId, String displayName, boolean signed) {
    }

    public record SignatureView(Long userId, String displayName, String typedName, int revision, String textHash,
            Instant signedAt) {
    }

    public record ClauseView(Long id, int position, ClauseCategory category, String title, String text, String basis,
            boolean needsDiscussion, boolean edited) {
    }

    public record HouseholdRef(Long id, String name) {
    }

    public record AgreementView(Long id, String title, int revision, HouseholdRef household, List<PartyView> parties,
            List<ClauseView> clauses, int toDiscuss, boolean membersChanged, String updatedByName, Instant createdAt,
            Instant updatedAt, Status status, String canonicalText, String textHash, List<SignatureView> signatures,
            boolean signedByMe, Instant signaturesClearedAt, String signaturesClearedByName) {
    }

    public record AgreementSummary(Long id, String title, List<String> partyNames, int toDiscuss, Status status,
            Instant updatedAt) {
    }
}
