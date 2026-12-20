package com.campusnest.agreement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.agreement.AgreementCompiler.Party;
import com.campusnest.agreement.AgreementDtos.AgreementSummary;
import com.campusnest.agreement.AgreementDtos.AgreementView;
import com.campusnest.agreement.AgreementDtos.ClauseBody;
import com.campusnest.agreement.AgreementDtos.ClauseView;
import com.campusnest.agreement.AgreementDtos.CreateBody;
import com.campusnest.agreement.AgreementDtos.HouseholdRef;
import com.campusnest.agreement.AgreementDtos.PartyView;
import com.campusnest.agreement.AgreementDtos.SignBody;
import com.campusnest.agreement.AgreementDtos.SignatureView;
import com.campusnest.agreement.AgreementDtos.Status;
import com.campusnest.auth.UserAccount;
import com.campusnest.auth.UserAccountRepository;
import com.campusnest.common.Names;
import com.campusnest.common.error.ApiException;
import com.campusnest.roommate.ConflictSimulator.Habits;
import com.campusnest.roommate.Household;
import com.campusnest.roommate.HouseholdMember;
import com.campusnest.roommate.HouseholdRepository;
import com.campusnest.roommate.RoommateProfile;
import com.campusnest.roommate.RoommateProfileRepository;
import com.campusnest.roommate.RoommateRequestRepository;
import com.campusnest.roommate.RoommateTypes.RequestStatus;

/**
 * B18 roommate agreements. Parties are a pair of connected students, or every member of a household. Any party can
 * edit; every change raises the revision, and an edit based on an older revision is refused (someone else changed it
 * meanwhile), so nobody overwrites another person's change without seeing it.
 */
@Service
public class AgreementService {

    private final AgreementRepository agreements;
    private final RoommateProfileRepository profiles;
    private final RoommateRequestRepository connections;
    private final HouseholdRepository households;
    private final UserAccountRepository users;

    public AgreementService(AgreementRepository agreements, RoommateProfileRepository profiles,
            RoommateRequestRepository connections, HouseholdRepository households, UserAccountRepository users) {
        this.agreements = agreements;
        this.profiles = profiles;
        this.connections = connections;
        this.households = households;
        this.users = users;
    }

    public record Created(AgreementView agreement, boolean created) {
    }

    @Transactional
    public Created create(Long viewerId, CreateBody body) {
        if ((body.withUserId() == null) == (body.householdId() == null)) {
            throw ApiException.badRequest("INVALID_REQUEST", "Choose either a roommate connection or your household.");
        }
        UserAccount me = users.getReferenceById(viewerId);
        if (body.householdId() != null) {
            Household h = households.findByMember(viewerId).filter(x -> x.getId().equals(body.householdId()))
                    .orElseThrow(() -> ApiException.notFound("HOUSEHOLD_NOT_FOUND", "You are not in this household."));
            var existing = agreements.findByHouseholdId(h.getId());
            if (existing.isPresent()) {
                return new Created(toView(existing.get(), viewerId), false);
            }
            List<UserAccount> members = h.getMembers().stream().map(HouseholdMember::getUser).toList();
            if (members.size() < 2) {
                throw ApiException.conflict("HOUSEHOLD_TOO_SMALL", "Invite the people you live with first: an agreement needs at least two people.");
            }
            Agreement a = new Agreement(h, trimTo(h.getName() + ": house agreement", 100), members, me);
            a.replaceGenerated(AgreementCompiler.compile(parties(members), h.getRentPerPerson()));
            return new Created(toView(agreements.save(a), viewerId), true);
        }

        Long otherId = body.withUserId();
        boolean connected = !otherId.equals(viewerId) && connections.findActiveBetween(viewerId, otherId).stream()
                .anyMatch(r -> r.getStatus() == RequestStatus.ACCEPTED);
        if (!connected) {
            throw ApiException.notFound("STUDENT_NOT_FOUND", "You can make an agreement only with a roommate connection.");
        }
        var existing = agreements.findPair(viewerId, otherId);
        if (existing.isPresent()) {
            return new Created(toView(existing.get(), viewerId), false);
        }
        UserAccount other = users.getReferenceById(otherId);
        List<UserAccount> pair = List.of(me, other);
        Agreement a = new Agreement(null, trimTo("Roommate agreement: " + Names.shortName(me.getDisplayName()) + " and "
                + Names.shortName(other.getDisplayName()), 100), pair, me);
        a.replaceGenerated(AgreementCompiler.compile(parties(pair), null));
        return new Created(toView(agreements.save(a), viewerId), true);
    }

    @Transactional(readOnly = true)
    public List<AgreementSummary> mine(Long viewerId) {
        return agreements.findByParty(viewerId).stream().map(a -> new AgreementSummary(a.getId(), a.getTitle(),
                a.getParties().stream().map(UserAccount::getDisplayName).sorted().toList(), toDiscuss(a), status(a),
                a.getUpdatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AgreementView get(Long viewerId, Long id) {
        return toView(requireParty(viewerId, id), viewerId);
    }

    @Transactional
    public AgreementView rename(Long viewerId, Long id, int revision, String title) {
        Agreement a = requireCurrent(viewerId, id, revision);
        a.rename(title);
        a.touch(users.getReferenceById(viewerId));
        return saved(a, viewerId);
    }

    @Transactional
    public AgreementView updateClause(Long viewerId, Long id, Long clauseId, ClauseBody body) {
        Agreement a = requireCurrent(viewerId, id, body.revision());
        AgreementClause c = clause(a, clauseId);
        boolean discuss = body.needsDiscussion() == null ? c.isNeedsDiscussion() : body.needsDiscussion();
        if (c.update(body.title(), body.text(), discuss)) {
            a.touch(users.getReferenceById(viewerId));
        }
        return saved(a, viewerId);
    }

    @Transactional
    public AgreementView addClause(Long viewerId, Long id, ClauseBody body) {
        Agreement a = requireCurrent(viewerId, id, body.revision());
        if (a.getClauses().size() >= Agreement.MAX_CLAUSES) {
            throw ApiException.conflict("TOO_MANY_CLAUSES", "An agreement can have at most " + Agreement.MAX_CLAUSES + " clauses.");
        }
        a.addCustom(body.title().trim(), body.text().trim());
        a.touch(users.getReferenceById(viewerId));
        return saved(a, viewerId);
    }

    @Transactional
    public AgreementView deleteClause(Long viewerId, Long id, Long clauseId, int revision) {
        Agreement a = requireCurrent(viewerId, id, revision);
        a.removeClause(clause(a, clauseId));
        a.touch(users.getReferenceById(viewerId));
        return saved(a, viewerId);
    }

    /**
     * Writes the generated clauses again from everyone's current profile (custom clauses stay). For a household, the
     * parties become its current members.
     */
    @Transactional
    public AgreementView rebuild(Long viewerId, Long id, int revision) {
        Agreement a = requireCurrent(viewerId, id, revision);
        List<UserAccount> people = new ArrayList<>(a.getParties());
        Integer rent = null;
        if (a.getHousehold() != null) {
            people = a.getHousehold().getMembers().stream().map(HouseholdMember::getUser).toList();
            if (people.size() < 2) {
                throw ApiException.conflict("HOUSEHOLD_TOO_SMALL", "The household needs at least two members for an agreement.");
            }
            rent = a.getHousehold().getRentPerPerson();
            a.setParties(people);
        }
        a.replaceGenerated(AgreementCompiler.compile(parties(people), rent));
        a.touch(users.getReferenceById(viewerId));
        return saved(a, viewerId);
    }

    /**
     * B19: signs the current version. The client sends the hash of the text it showed, so a signature can never be
     * attached to different words than the ones on the screen. Signing does not change the revision.
     */
    @Transactional
    public AgreementView sign(Long viewerId, Long id, SignBody body) {
        Agreement a = requireCurrent(viewerId, id, body.revision());
        if (!Boolean.TRUE.equals(body.consent())) {
            throw ApiException.badRequest("CONSENT_REQUIRED", "Tick the box to confirm you agree to this exact text.");
        }
        UserAccount me = a.getParties().stream().filter(u -> u.getId().equals(viewerId)).findFirst().orElseThrow();
        if (!AgreementText.sameName(body.typedName(), me.getDisplayName())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NAME_MISMATCH", "Type your name exactly as it appears on your account.",
                    Map.of("typedName", "Type “" + me.getDisplayName() + "”."));
        }
        if (toDiscuss(a) > 0) {
            throw ApiException.conflict("STILL_TO_DISCUSS", "Agree every clause first: " + toDiscuss(a) + " still marked to discuss.");
        }
        if (!textHash(a).equals(body.textHash().toLowerCase(java.util.Locale.ROOT))) {
            throw ApiException.conflict("TEXT_CHANGED", "The text you signed is not the current text. Reload and read it again.");
        }
        if (a.signedBy(viewerId)) {
            throw ApiException.conflict("ALREADY_SIGNED", "You have already signed this version.");
        }
        a.sign(me, body.typedName().strip().replaceAll("\\s+", " "), textHash(a));
        return saved(a, viewerId);
    }

    @Transactional
    public AgreementView withdrawSignature(Long viewerId, Long id) {
        Agreement a = requireParty(viewerId, id);
        if (!a.withdrawSignature(viewerId)) {
            throw ApiException.conflict("NOT_SIGNED", "You have not signed this version.");
        }
        return saved(a, viewerId);
    }

    @Transactional
    public void delete(Long viewerId, Long id, int revision) {
        agreements.delete(requireCurrent(viewerId, id, revision));
    }

    // ---------------- helpers ----------------

    private List<Party> parties(List<UserAccount> people) {
        Map<Long, RoommateProfile> byId = profiles.findAllById(people.stream().map(UserAccount::getId).toList()).stream()
                .collect(Collectors.toMap(RoommateProfile::getUserId, Function.identity()));
        List<String> missing = people.stream().filter(u -> !byId.containsKey(u.getId()))
                .map(u -> Names.shortName(u.getDisplayName())).toList();
        if (!missing.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOMMATE_PROFILE_REQUIRED",
                    AgreementCompiler.names(missing) + " must fill in the roommate profile first: the agreement is built from it.");
        }
        return people.stream().map(u -> {
            RoommateProfile p = byId.get(u.getId());
            return new Party(Habits.of(Names.shortName(u.getDisplayName()), p), p.getBudgetMin(), p.getBudgetMax());
        }).toList();
    }

    private Agreement requireParty(Long viewerId, Long id) {
        return agreements.findById(id).filter(a -> a.hasParty(viewerId))
                .orElseThrow(() -> ApiException.notFound("AGREEMENT_NOT_FOUND", "Agreement not found."));
    }

    private Agreement requireCurrent(Long viewerId, Long id, int revision) {
        Agreement a = requireParty(viewerId, id);
        if (a.getRevision() != revision) {
            throw ApiException.conflict("STALE_REVISION",
                    "Someone else changed this agreement a moment ago. Reload it, check their change, and try again.");
        }
        return a;
    }

    /** Flushes first, so clauses added in this change have their ids in the response. */
    private AgreementView saved(Agreement a, Long viewerId) {
        agreements.flush();
        return toView(a, viewerId);
    }

    private static AgreementClause clause(Agreement a, Long clauseId) {
        return a.getClauses().stream().filter(c -> c.getId().equals(clauseId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("CLAUSE_NOT_FOUND", "Clause not found."));
    }

    private static int toDiscuss(Agreement a) {
        return (int) a.getClauses().stream().filter(AgreementClause::isNeedsDiscussion).count();
    }

    private static String trimTo(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    static String canonicalText(Agreement a) {
        return AgreementText.canonical(a.getTitle(), a.getParties().stream().map(UserAccount::getDisplayName).toList(),
                a.getRevision(), a.getClauses().stream()
                        .map(c -> new AgreementText.ClauseText(c.getPosition(), c.getTitle(), c.getText())).toList());
    }

    static String textHash(Agreement a) {
        return AgreementText.sha256(canonicalText(a));
    }

    static Status status(Agreement a) {
        long signed = a.getSignatures().stream().filter(s -> s.getRevision() == a.getRevision()).count();
        return signed == 0 ? Status.DRAFT : signed >= a.getParties().size() ? Status.SIGNED : Status.SIGNING;
    }

    AgreementView toView(Agreement a, Long viewerId) {
        Household h = a.getHousehold();
        boolean membersChanged = false;
        if (h != null) {
            Set<Long> members = h.getMembers().stream().map(m -> m.getUser().getId()).collect(Collectors.toSet());
            Set<Long> parties = a.getParties().stream().map(UserAccount::getId).collect(Collectors.toSet());
            membersChanged = !members.equals(parties);
        }
        List<PartyView> parties = a.getParties().stream().sorted(Comparator.comparing(UserAccount::getDisplayName))
                .map(u -> new PartyView(u.getId(), u.getDisplayName(), a.signedBy(u.getId()))).toList();
        List<SignatureView> signatures = a.getSignatures().stream().map(s -> new SignatureView(s.getUser().getId(),
                s.getUser().getDisplayName(), s.getTypedName(), s.getRevision(), s.getTextHash(), s.getSignedAt())).toList();
        String text = canonicalText(a);
        List<ClauseView> clauses = a.getClauses().stream().map(c -> new ClauseView(c.getId(), c.getPosition(),
                c.getCategory(), c.getTitle(), c.getText(), c.getBasis(), c.isNeedsDiscussion(), c.isEdited())).toList();
        return new AgreementView(a.getId(), a.getTitle(), a.getRevision(), h == null ? null : new HouseholdRef(h.getId(), h.getName()),
                parties, clauses, toDiscuss(a), membersChanged,
                a.getUpdatedBy() == null ? null : a.getUpdatedBy().getDisplayName(), a.getCreatedAt(), a.getUpdatedAt(),
                status(a), text, AgreementText.sha256(text), signatures, a.signedBy(viewerId), a.getSignaturesClearedAt(),
                a.getSignaturesClearedBy() == null ? null : a.getSignaturesClearedBy().getDisplayName());
    }
}
