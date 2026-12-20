package com.campusnest.roommate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.auth.AccountStatus;
import com.campusnest.auth.UserAccount;
import com.campusnest.auth.UserAccountRepository;
import com.campusnest.common.Names;
import com.campusnest.common.error.ApiException;
import com.campusnest.roommate.CompatibilityScorer.Side;
import com.campusnest.roommate.GroupScorer.GroupResult;
import com.campusnest.roommate.GroupScorer.Member;
import com.campusnest.roommate.HouseholdDtos.ConnectionOption;
import com.campusnest.roommate.HouseholdDtos.HouseholdMatch;
import com.campusnest.roommate.HouseholdDtos.HouseholdRequestBody;
import com.campusnest.roommate.HouseholdDtos.HouseholdSummary;
import com.campusnest.roommate.HouseholdDtos.HouseholdView;
import com.campusnest.roommate.HouseholdDtos.InviteForMe;
import com.campusnest.roommate.HouseholdDtos.JoinRequestView;
import com.campusnest.roommate.HouseholdDtos.MemberView;
import com.campusnest.roommate.HouseholdDtos.MyJoinRequest;
import com.campusnest.roommate.HouseholdDtos.SentInviteView;
import com.campusnest.roommate.HouseholdDtos.VoteView;
import com.campusnest.roommate.HouseholdRequest.Kind;
import com.campusnest.roommate.HouseholdRequest.Status;
import com.campusnest.roommate.RoommateTypes.RequestStatus;
import com.campusnest.student.StudentProfile;
import com.campusnest.student.StudentProfileRepository;

/**
 * B17 households and group matching.
 *
 * Rules:
 * - Every member needs a roommate profile; a student is in at most one household (max {@link Household#MAX_MEMBERS}).
 * - A member may invite only their own accepted roommate connections; the invitee decides.
 * - Any student may ask to join a household with open spots if they are compatible with EVERY member
 *   ({@link GroupScorer}); they join only when every current member approves. One "no" declines the request.
 * - Members see each other's full names and contact details. Outsiders see first name + initial previews only.
 * - Blocks between the student and any member hide the household and stop requests.
 */
@Service
public class HouseholdService {

    static final int MAX_JOIN_REQUESTS_PER_DAY = 5;
    static final int DECLINE_COOL_DOWN_DAYS = 30;

    private final HouseholdRepository households;
    private final HouseholdRequestRepository requests;
    private final RoommateProfileRepository profiles;
    private final RoommateRequestRepository connections;
    private final RoommateBlockRepository blocks;
    private final StudentProfileRepository studentProfiles;
    private final UserAccountRepository users;

    public HouseholdService(HouseholdRepository households, HouseholdRequestRepository requests,
            RoommateProfileRepository profiles, RoommateRequestRepository connections, RoommateBlockRepository blocks,
            StudentProfileRepository studentProfiles, UserAccountRepository users) {
        this.households = households;
        this.requests = requests;
        this.profiles = profiles;
        this.connections = connections;
        this.blocks = blocks;
        this.studentProfiles = studentProfiles;
        this.users = users;
    }

    // ---------------- my household ----------------

    @Transactional(readOnly = true)
    public Optional<HouseholdView> mine(Long userId) {
        return households.findByMember(userId).map(h -> toView(h, userId));
    }

    @Transactional
    public HouseholdView create(Long userId, HouseholdRequestBody body) {
        requireProfile(userId);
        if (households.findByMember(userId).isPresent()) {
            throw ApiException.conflict("ALREADY_IN_HOUSEHOLD", "You are already in a household. Leave it first.");
        }
        Household h = new Household(body.name());
        h.update(body.name(), body.locality(), body.rentPerPerson(), body.openSpots(), body.about());
        h.addMember(users.getReferenceById(userId));
        households.save(h);
        cancelOtherPending(userId, null);
        return toView(h, userId);
    }

    @Transactional
    public HouseholdView update(Long userId, HouseholdRequestBody body) {
        Household h = requireMembership(userId);
        h.update(body.name(), body.locality(), body.rentPerPerson(), body.openSpots(), body.about());
        if (h.getOpenSpots() == 0) {
            closePendingJoins(h, Status.CANCELLED);
        }
        return toView(h, userId);
    }

    /** Leaving is always allowed. The last member leaving dissolves the household. */
    @Transactional
    public void leave(Long userId) {
        Household h = requireMembership(userId);
        h.removeMember(userId);
        if (h.getMembers().isEmpty()) {
            households.delete(h);
            return;
        }
        // The leaver's vote no longer counts; requests that everyone left has approved can now go through.
        for (HouseholdRequest r : requests.findByHouseholdIdAndStatusOrderByCreatedAtAsc(h.getId(), Status.PENDING)) {
            if (r.getStatus() != Status.PENDING) {
                continue; // closed earlier in this loop (the household filled up)
            }
            if (r.getKind() == Kind.JOIN) {
                completeIfApproved(r);
            } else if (r.getInvitedBy() != null && r.getInvitedBy().getId().equals(userId)) {
                r.close(Status.WITHDRAWN);
            }
        }
    }

    /**
     * Demo data only: a household of existing sample students. Skipped if it exists, or if any of them is
     * already in a household (never moves a real member).
     */
    @Transactional
    public void ensureSampleHousehold(String name, String locality, int rentPerPerson, int openSpots, String about,
            List<UserAccount> members) {
        if (members.isEmpty() || members.stream().anyMatch(u -> households.findByMember(u.getId()).isPresent())) {
            return;
        }
        Household h = new Household(name);
        h.update(name, locality, rentPerPerson, openSpots, about);
        members.forEach(h::addMember);
        households.save(h);
    }

    // ---------------- invitations (connections only) ----------------

    @Transactional
    public HouseholdView invite(Long memberId, Long studentId, String message) {
        Household h = requireMembership(memberId);
        boolean connected = connections.findActiveBetween(memberId, studentId).stream()
                .anyMatch(r -> r.getStatus() == RequestStatus.ACCEPTED);
        if (!connected) {
            throw ApiException.conflict("NOT_CONNECTED", "You can invite only students you are connected with as roommates.");
        }
        requireRoom(h);
        requireCanJoin(studentId, h);
        h.getMembers().forEach(m -> requireNotBlocked(studentId, m.getUser().getId()));
        requests.save(new HouseholdRequest(h, Kind.INVITE, users.getReferenceById(studentId),
                users.getReferenceById(memberId), message));
        return toView(h, memberId);
    }

    @Transactional(readOnly = true)
    public List<InviteForMe> invitesForMe(Long studentId) {
        Side me = side(studentId);
        return requests.findByStudentIdAndStatus(studentId, Status.PENDING).stream()
                .filter(r -> r.getKind() == Kind.INVITE)
                .map(r -> new InviteForMe(r.getId(), summary(r.getHousehold()),
                        r.getInvitedBy() == null ? null : Names.shortName(r.getInvitedBy().getDisplayName()),
                        r.getMessage(), r.getCreatedAt(), me == null ? null : fit(me, r.getHousehold())))
                .toList();
    }

    /** The invitee accepts or declines; the member who invited (or any member) may withdraw. */
    @Transactional
    public void answerInvite(Long userId, Long requestId, String action) {
        HouseholdRequest r = requests.findById(requestId).filter(x -> x.getKind() == Kind.INVITE)
                .filter(x -> x.getStudent().getId().equals(userId) || x.getHousehold().hasMember(userId))
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Invitation not found."));
        requirePending(r);
        boolean invitee = r.getStudent().getId().equals(userId);
        switch (action) {
            case "accept" -> {
                requireInvitee(invitee);
                Household h = r.getHousehold();
                requireRoom(h);
                requireCanJoin(userId, h, false);
                h.getMembers().forEach(m -> requireNotBlocked(userId, m.getUser().getId()));
                join(h, r);
            }
            case "decline" -> {
                requireInvitee(invitee);
                r.close(Status.DECLINED);
            }
            case "withdraw" -> {
                if (invitee) {
                    throw ApiException.conflict("NOT_ALLOWED", "Decline the invitation instead.");
                }
                r.close(Status.WITHDRAWN);
            }
            default -> throw ApiException.badRequest("INVALID_ACTION", "Unknown action.");
        }
    }

    // ---------------- finding a household to join ----------------

    @Transactional(readOnly = true)
    public List<HouseholdMatch> matches(Long viewerId) {
        Side me = requireSide(viewerId);
        Set<Long> blocked = blockedEitherWay(viewerId);
        Map<Long, HouseholdRequest> mineByHousehold = requests.findByStudentIdAndKindOrderByCreatedAtDesc(viewerId, Kind.JOIN)
                .stream().collect(Collectors.toMap(r -> r.getHousehold().getId(), Function.identity(), (a, b) -> a));
        List<HouseholdMatch> out = new ArrayList<>();
        for (Household h : households.findWithOpenSpots()) {
            List<Long> ids = h.memberIds();
            if (ids.contains(viewerId) || ids.stream().anyMatch(blocked::contains) || !allActive(h)) {
                continue;
            }
            GroupResult fit = fit(me, h);
            if (!fit.compatible()) {
                continue;
            }
            HouseholdRequest mine = mineByHousehold.get(h.getId());
            out.add(new HouseholdMatch(summary(h), fit, mine == null ? null : mine.getStatus(), mine == null ? null : mine.getId()));
        }
        out.sort(Comparator.comparing((HouseholdMatch m) -> m.fit().percent()).reversed());
        return out;
    }

    @Transactional
    public MyJoinRequest askToJoin(Long studentId, Long householdId, String message) {
        Side me = requireSide(studentId);
        Household h = households.findById(householdId).filter(this::allActive)
                .orElseThrow(() -> ApiException.notFound("HOUSEHOLD_NOT_FOUND", "Household not found."));
        h.getMembers().forEach(m -> requireNotBlocked(studentId, m.getUser().getId()));
        if (h.getOpenSpots() == 0) {
            throw ApiException.conflict("HOUSEHOLD_FULL", "This household has no open spot right now.");
        }
        requireCanJoin(studentId, h);
        Instant coolDown = Instant.now().minus(Duration.ofDays(DECLINE_COOL_DOWN_DAYS));
        boolean recentlyDeclined = requests.findByStudentIdAndKindOrderByCreatedAtDesc(studentId, Kind.JOIN).stream()
                .anyMatch(r -> r.getHousehold().getId().equals(householdId) && r.getStatus() == Status.DECLINED
                        && r.getDecidedAt() != null && r.getDecidedAt().isAfter(coolDown));
        if (recentlyDeclined) {
            throw ApiException.conflict("RECENTLY_DECLINED",
                    "This household said no to your request recently. You can ask again after " + DECLINE_COOL_DOWN_DAYS + " days.");
        }
        if (!fit(me, h).compatible()) {
            throw ApiException.conflict("NOT_COMPATIBLE", "Your preferences and a member's rule this household out.");
        }
        if (requests.countByStudentIdAndKindAndCreatedAtAfter(studentId, Kind.JOIN,
                Instant.now().minus(Duration.ofHours(24))) >= MAX_JOIN_REQUESTS_PER_DAY) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS",
                    "You have asked to join several households today. Please try again tomorrow.");
        }
        HouseholdRequest r = requests.save(new HouseholdRequest(h, Kind.JOIN, users.getReferenceById(studentId), null, message));
        return toMyRequest(r);
    }

    @Transactional(readOnly = true)
    public List<MyJoinRequest> myJoinRequests(Long studentId) {
        return requests.findByStudentIdAndKindOrderByCreatedAtDesc(studentId, Kind.JOIN).stream().map(this::toMyRequest).toList();
    }

    @Transactional
    public void withdrawJoin(Long studentId, Long requestId) {
        HouseholdRequest r = requests.findById(requestId)
                .filter(x -> x.getKind() == Kind.JOIN && x.getStudent().getId().equals(studentId))
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Request not found."));
        requirePending(r);
        r.close(Status.WITHDRAWN);
    }

    /** A member's vote on a join request. All members must approve; one "no" declines it. */
    @Transactional
    public HouseholdView vote(Long memberId, Long requestId, boolean approve) {
        Household h = requireMembership(memberId);
        HouseholdRequest r = requests.findById(requestId)
                .filter(x -> x.getKind() == Kind.JOIN && x.getHousehold().getId().equals(h.getId()))
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Request not found."));
        requirePending(r);
        r.vote(users.getReferenceById(memberId), approve);
        if (!approve) {
            r.close(Status.DECLINED);
        } else {
            completeIfApproved(r);
        }
        return toView(h, memberId);
    }

    // ---------------- rules ----------------

    private void completeIfApproved(HouseholdRequest r) {
        Household h = r.getHousehold();
        Set<Long> approvedBy = r.getVotes().stream().filter(HouseholdVote::isApprove)
                .map(v -> v.getMember().getId()).collect(Collectors.toSet());
        if (!approvedBy.containsAll(h.memberIds())) {
            return;
        }
        Long studentId = r.getStudent().getId();
        if (h.getOpenSpots() == 0 || h.getMembers().size() >= Household.MAX_MEMBERS
                || households.findByMember(studentId).isPresent()) {
            r.close(Status.CANCELLED);
            return;
        }
        join(h, r);
    }

    private void join(Household h, HouseholdRequest r) {
        Long studentId = r.getStudent().getId();
        h.addMember(r.getStudent());
        h.spotTaken();
        r.close(Status.ACCEPTED);
        cancelOtherPending(studentId, r.getId());
        if (h.getOpenSpots() == 0) {
            closePendingJoins(h, Status.CANCELLED);
        }
    }

    /** The student is now in a household: their other invitations and join requests close. */
    private void cancelOtherPending(Long studentId, Long exceptId) {
        for (HouseholdRequest other : requests.findByStudentIdAndStatus(studentId, Status.PENDING)) {
            if (!other.getId().equals(exceptId)) {
                other.close(Status.CANCELLED);
            }
        }
    }

    private void closePendingJoins(Household h, Status status) {
        for (HouseholdRequest r : requests.findByHouseholdIdAndStatusOrderByCreatedAtAsc(h.getId(), Status.PENDING)) {
            if (r.getKind() == Kind.JOIN) {
                r.close(status);
            }
        }
    }

    private void requireCanJoin(Long studentId, Household h) {
        requireCanJoin(studentId, h, true);
    }

    /** {@code newRequest} false when the pending request is the one being accepted. */
    private void requireCanJoin(Long studentId, Household h, boolean newRequest) {
        requireProfile(studentId);
        UserAccount u = users.findById(studentId).filter(x -> x.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("STUDENT_NOT_FOUND", "Student not found."));
        if (u.getRole() != com.campusnest.auth.Role.STUDENT) {
            throw ApiException.notFound("STUDENT_NOT_FOUND", "Student not found.");
        }
        if (h.hasMember(studentId)) {
            throw ApiException.conflict("ALREADY_MEMBER", "This student is already in the household.");
        }
        if (households.findByMember(studentId).isPresent()) {
            throw ApiException.conflict("ALREADY_IN_HOUSEHOLD", "This student is already in a household.");
        }
        if (newRequest && requests.existsByHouseholdIdAndStudentIdAndStatus(h.getId(), studentId, Status.PENDING)) {
            throw ApiException.conflict("REQUEST_EXISTS", "There is already a pending request for this household.");
        }
    }

    private static void requireRoom(Household h) {
        if (h.getMembers().size() >= Household.MAX_MEMBERS) {
            throw ApiException.conflict("HOUSEHOLD_FULL", "A household can have at most " + Household.MAX_MEMBERS + " members.");
        }
    }

    private void requireNotBlocked(Long a, Long b) {
        if (blockedEitherWay(a).contains(b)) {
            throw ApiException.notFound("HOUSEHOLD_NOT_FOUND", "Household not found.");
        }
    }

    private static void requirePending(HouseholdRequest r) {
        if (r.getStatus() != Status.PENDING) {
            throw ApiException.conflict("REQUEST_CLOSED", "This request has already been answered.");
        }
    }

    private static void requireInvitee(boolean invitee) {
        if (!invitee) {
            throw ApiException.conflict("NOT_ALLOWED", "Only the invited student can answer an invitation.");
        }
    }

    private Household requireMembership(Long userId) {
        return households.findByMember(userId)
                .orElseThrow(() -> ApiException.notFound("NO_HOUSEHOLD", "You are not in a household."));
    }

    private RoommateProfile requireProfile(Long userId) {
        return profiles.findById(userId).orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "ROOMMATE_PROFILE_REQUIRED",
                "Create your roommate profile first, so households can see how well you fit."));
    }

    private Side requireSide(Long userId) {
        RoommateProfile p = requireProfile(userId);
        return Side.of(p, studentProfiles.findById(userId).map(StudentProfile::getGender).orElse(null));
    }

    private Side side(Long userId) {
        return profiles.findById(userId)
                .map(p -> Side.of(p, studentProfiles.findById(userId).map(StudentProfile::getGender).orElse(null)))
                .orElse(null);
    }

    private boolean allActive(Household h) {
        return h.getMembers().stream().allMatch(m -> m.getUser().getStatus() == AccountStatus.ACTIVE);
    }

    private Set<Long> blockedEitherWay(Long userId) {
        Set<Long> ids = new HashSet<>();
        for (RoommateBlock b : blocks.findInvolving(userId)) {
            ids.add(b.getBlocker().getId().equals(userId) ? b.getBlocked().getId() : b.getBlocker().getId());
        }
        return ids;
    }

    // ---------------- views ----------------

    GroupResult fit(Side student, Household h) {
        List<Long> ids = h.memberIds();
        Map<Long, RoommateProfile> rp = byId(profiles.findAllById(ids), RoommateProfile::getUserId);
        Map<Long, StudentProfile> sp = byId(studentProfiles.findAllById(ids), StudentProfile::getUserId);
        List<Member> members = ids.stream().filter(rp::containsKey).map(id -> new Member(
                RoommateService.preview(rp.get(id), sp.get(id)),
                Side.of(rp.get(id), sp.get(id) == null ? null : sp.get(id).getGender()))).toList();
        return GroupScorer.score(student, h.getRentPerPerson(), members);
    }

    private HouseholdSummary summary(Household h) {
        return new HouseholdSummary(h.getId(), h.getName(), h.getLocality(), h.getRentPerPerson(), h.getOpenSpots(),
                h.getAbout(), h.getMembers().size());
    }

    private MyJoinRequest toMyRequest(HouseholdRequest r) {
        Household h = r.getHousehold();
        int approvals = (int) r.getVotes().stream().filter(HouseholdVote::isApprove)
                .filter(v -> h.hasMember(v.getMember().getId())).count();
        return new MyJoinRequest(r.getId(), summary(h), r.getStatus(), approvals, h.getMembers().size(),
                r.getCreatedAt(), r.getDecidedAt());
    }

    private HouseholdView toView(Household h, Long viewerId) {
        List<Long> ids = h.memberIds();
        Map<Long, StudentProfile> sp = byId(studentProfiles.findAllById(ids), StudentProfile::getUserId);
        List<MemberView> members = h.getMembers().stream().map(m -> {
            UserAccount u = m.getUser();
            StudentProfile s = sp.get(u.getId());
            return new MemberView(u.getId(), u.getDisplayName(), u.getEmail(), u.getPhone(),
                    s != null && s.getCollege() != null ? s.getCollege().getShortName() : null,
                    s == null ? null : s.getCourse(), s == null ? null : s.getYearOfStudy(), m.getJoinedAt(),
                    u.getId().equals(viewerId));
        }).toList();

        List<HouseholdRequest> pending = requests.findByHouseholdIdAndStatusOrderByCreatedAtAsc(h.getId(), Status.PENDING);
        List<JoinRequestView> joins = new ArrayList<>();
        List<SentInviteView> invites = new ArrayList<>();
        for (HouseholdRequest r : pending) {
            if (r.getKind() == Kind.INVITE) {
                invites.add(new SentInviteView(r.getId(), r.getStudent().getDisplayName(),
                        r.getInvitedBy() == null ? null : r.getInvitedBy().getDisplayName(), r.getCreatedAt()));
                continue;
            }
            Long applicant = r.getStudent().getId();
            RoommateProfile ap = profiles.findById(applicant).orElse(null);
            if (ap == null) {
                continue;
            }
            StudentProfile as = studentProfiles.findById(applicant).orElse(null);
            Map<Long, Boolean> votes = r.getVotes().stream()
                    .collect(Collectors.toMap(v -> v.getMember().getId(), HouseholdVote::isApprove));
            joins.add(new JoinRequestView(r.getId(), RoommateService.preview(ap, as), r.getMessage(), r.getCreatedAt(),
                    fit(Side.of(ap, as == null ? null : as.getGender()), h),
                    h.getMembers().stream().map(m -> new VoteView(m.getUser().getId(), m.getUser().getDisplayName(),
                            votes.get(m.getUser().getId()))).toList(),
                    votes.get(viewerId)));
        }

        Set<Long> pendingInvitees = pending.stream().map(r -> r.getStudent().getId()).collect(Collectors.toSet());
        List<ConnectionOption> invitable = connections.findInvolving(viewerId).stream()
                .filter(c -> c.getStatus() == RequestStatus.ACCEPTED)
                .map(c -> c.getFrom().getId().equals(viewerId) ? c.getTo() : c.getFrom())
                .filter(u -> !ids.contains(u.getId()) && !pendingInvitees.contains(u.getId()))
                .filter(u -> households.findByMember(u.getId()).isEmpty())
                .map(u -> new ConnectionOption(u.getId(), u.getDisplayName()))
                .distinct().toList();
        return new HouseholdView(h.getId(), h.getName(), h.getLocality(), h.getRentPerPerson(), h.getOpenSpots(),
                h.getAbout(), members, joins, invites, invitable, h.getUpdatedAt());
    }

    private static <T> Map<Long, T> byId(Collection<T> items, Function<T, Long> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity()));
    }
}
