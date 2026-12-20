package com.campusnest.roommate;

import java.time.Instant;
import java.util.List;

import com.campusnest.moderation.CleanLanguage;
import com.campusnest.roommate.GroupScorer.GroupResult;
import com.campusnest.roommate.HouseholdRequest.Status;
import com.campusnest.roommate.RoommateDtos.PersonPreview;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class HouseholdDtos {

    private HouseholdDtos() {
    }

    public record HouseholdRequestBody(
            @NotBlank @Size(min = 3, max = 80) @CleanLanguage(area = "household") String name,
            @Size(max = 100) @CleanLanguage(area = "household") String locality,
            @Min(1000) @Max(200000) Integer rentPerPerson,
            @NotNull @Min(0) @Max(5) Integer openSpots,
            @Size(max = 300) @CleanLanguage(area = "household") String about) {
    }

    public record InviteBody(@NotNull Long studentId, @Size(max = 500) @CleanLanguage(area = "household") String message) {
    }

    public record JoinBody(@Size(max = 500) @CleanLanguage(area = "household") String message) {
    }

    public record VoteBody(@NotNull Boolean approve) {
    }

    /** Fellow members see each other's full name and contact details: living together needs them. */
    public record MemberView(Long userId, String displayName, String email, String phone, String college, String course,
            Short yearOfStudy, Instant joinedAt, boolean me) {
    }

    public record VoteView(Long memberId, String memberName, Boolean approve) {
    }

    /** A pending request to join, as the members see it: who, how they fit each member, and who has voted. */
    public record JoinRequestView(Long id, PersonPreview applicant, String message, Instant createdAt, GroupResult fit,
            List<VoteView> votes, Boolean myVote) {
    }

    public record SentInviteView(Long id, String inviteeName, String invitedByName, Instant createdAt) {
    }

    public record ConnectionOption(Long userId, String displayName) {
    }

    public record HouseholdView(Long id, String name, String locality, Integer rentPerPerson, int openSpots, String about,
            List<MemberView> members, List<JoinRequestView> joinRequests, List<SentInviteView> invites,
            List<ConnectionOption> invitable, Instant updatedAt) {
    }

    /** What a student sees about a household they are not in (members as privacy-limited previews). */
    public record HouseholdSummary(Long id, String name, String locality, Integer rentPerPerson, int openSpots,
            String about, int memberCount) {
    }

    public record HouseholdMatch(HouseholdSummary household, GroupResult fit, Status myRequestStatus, Long myRequestId) {
    }

    public record InviteForMe(Long id, HouseholdSummary household, String invitedByName, String message,
            Instant createdAt, GroupResult fit) {
    }

    public record MyJoinRequest(Long id, HouseholdSummary household, Status status, int approvals, int membersNeeded,
            Instant createdAt, Instant decidedAt) {
    }
}
