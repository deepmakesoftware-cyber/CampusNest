package com.campusnest.roommate;

import java.time.Instant;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.common.error.ApiException;
import com.campusnest.student.StudentPreferencesRepository;

@Service
public class AgreementService {
    private final JdbcTemplate db;
    private final GroupService groups;

    private final StudentPreferencesRepository budgets;

    public AgreementService(JdbcTemplate db, GroupService groups, StudentPreferencesRepository budgets) {
        this.budgets = budgets;
        this.db = db;
        this.groups = groups;
    }

    record Signer(String name, boolean me, String signature, Instant signedAt) {}
    record Document(String clauses, List<Signer> signers, boolean locked,
            List<ConflictSimulator.Conflict> conflicts, Set<String> rules) {}
    private record Stored(long id, String clauses) {}
    private record Signature(long user, String name, Instant at) {}

    @Transactional(readOnly = true)
    public Document view(String kind, long id, long user) {
        return document(kind, id, user, null, null, null);
    }

    @Transactional
    public Document sign(String kind, long id, long user, String signature, String reviewed) {
        return document(kind, id, user, signature, reviewed, null);
    }

    @Transactional
    public Document revise(String kind, long id, long user, HouseholdController.RuleChange change) {
        return document(kind, id, user, null, change.clauses(), change);
    }

    private Document document(String kind, long id, long user, String signature, String reviewed,
            HouseholdController.RuleChange change) {
        boolean signing = signature != null;
        boolean writing = signing || change != null;
        // Lock the match before the first insert so concurrent signatures share one snapshot.
        List<Long> ids;
        if ("pair".equals(kind)) {
            ids = db.query("select from_user_id,to_user_id from roommate_requests where id=? and status='ACCEPTED'"
                    + " and ? in (from_user_id,to_user_id)" + (writing ? " for update" : ""),
                    (rs, i) -> List.of(rs.getLong(1), rs.getLong(2)), id, user).stream().findFirst()
                    .orElseThrow(AgreementService::missing);
        } else if ("group".equals(kind)) {
            ids = groups.matchedMembers(id, user, writing);
        } else throw missing();

        var people = groups.roster(ids, false);
        String column = "pair".equals(kind) ? "request_id" : "group_id";
        var existing = db.query("select id,clauses from roommate_agreements where " + column + "=?",
                (rs, i) -> new Stored(rs.getLong(1), rs.getString(2)), id).stream().findFirst();
        var estimates = budgets.findAllById(ids);
        var conflicts = ConflictSimulator.simulate(people, estimates);
        var rules = new HashSet<>(db.queryForList("select rule_key from agreement_rules where " + column + "=?",
                String.class, id));
        String base = existing.map(Stored::clauses).orElseGet(() -> AgreementCompiler.compile(people, estimates));
        String text = existing.isPresent() ? base : withRules(base, conflicts, rules);
        if (change != null) {
            if (existing.isPresent()) throw ApiException.conflict("SIGNED", "Terms are fixed after the first signature.");
            if (!text.equals(reviewed)) throw ApiException.conflict("STALE_DRAFT", "Refresh to see the latest draft.");
            if (conflicts.stream().noneMatch(c -> c.key().equals(change.key()))) {
                throw ApiException.badRequest("UNKNOWN_RULE", "Choose a suggested rule.");
            }
            if (change.include() && rules.add(change.key())) {
                db.update("insert into agreement_rules(" + column + ",rule_key) values (?,?)", id, change.key());
            } else if (!change.include() && rules.remove(change.key())) {
                db.update("delete from agreement_rules where " + column + "=? and rule_key=?", id, change.key());
            }
            text = withRules(base, conflicts, rules);
        }
        Long documentId = existing.map(Stored::id).orElse(null);
        if (signing) {
            if (!text.equals(reviewed)) {
                throw ApiException.conflict("STALE_DRAFT", "The agreement changed. Refresh and review the new terms.");
            }
            String name = people.stream().filter(p -> p.getUserId() == user).findFirst().orElseThrow().getUser().getDisplayName();
            if (!name.equals(signature.strip())) {
                throw ApiException.badRequest("INVALID_SIGNATURE", "Type your own display name exactly as shown.");
            }
            if (documentId == null) {
                documentId = db.queryForObject("insert into roommate_agreements(" + column
                        + ", clauses) values (?,?) returning id", Long.class, id, text);
            }
            if (db.update("insert into agreement_signatures(agreement_id,user_id,signature) values (?,?,?) on conflict do nothing",
                    documentId, user, name) == 0) {
                throw ApiException.conflict("ALREADY_SIGNED", "Your signature is already recorded.");
            }
        }
        List<Signature> signatures = documentId == null ? List.of() : db.query(
                "select user_id,signature,signed_at from agreement_signatures where agreement_id=?",
                (rs, i) -> new Signature(rs.getLong(1), rs.getString(2), rs.getTimestamp(3).toInstant()), documentId);
        var signers = people.stream().map(p -> {
            var signed = signatures.stream().filter(s -> s.user == p.getUserId()).findFirst();
            return new Signer(signed.map(Signature::name).orElse(p.getUser().getDisplayName()), p.getUserId() == user,
                    signed.map(Signature::name).orElse(null), signed.map(Signature::at).orElse(null));
        }).toList();
        return new Document(text, signers, signatures.size() == ids.size(), conflicts, rules);
    }

    private static String withRules(String base, List<ConflictSimulator.Conflict> conflicts, Set<String> rules) {
        StringBuilder text = new StringBuilder(base);
        for (var c : conflicts) {
            if (rules.contains(c.key())) text.append("\n").append(c.topic()).append(" · compromise|").append(c.rule());
        }
        return text.toString();
    }

    private static ApiException missing() {
        return ApiException.notFound("NO_MATCH", "An accepted roommate match is required.");
    }
}
