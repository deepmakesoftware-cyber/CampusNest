package com.campusnest.roommate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.auth.AccountStatus;
import com.campusnest.common.ProfanityFilter;
import com.campusnest.common.error.ApiException;
import com.campusnest.roommate.CompatibilityScorer.Side;
import com.campusnest.student.StudentProfileRepository;

@Service
public class GroupService {
    private final JdbcTemplate db;
    private final RoommateProfileRepository profiles;
    private final StudentProfileRepository students;
    private final RoommateService roommates;

    public GroupService(JdbcTemplate db, RoommateProfileRepository profiles,
            StudentProfileRepository students, RoommateService roommates) {
        this.db = db;
        this.profiles = profiles;
        this.students = students;
        this.roommates = roommates;
    }

    record Application(long id, String name, int score, int approvals, boolean approved, boolean mine) {}
    record GroupView(long id, String name, String role, List<String> members, int confirmed,
            String preferences, Integer score, List<Application> applications, boolean matched) {}
    private record Group(long id, String name, List<Long> members, Set<Long> confirmed, Long joined) {
        boolean open() {
            return joined == null && members.size() == confirmed.size();
        }
    }

    private static ApiException unavailable() {
        return ApiException.notFound("GROUP_UNAVAILABLE", "This group or request is no longer available.");
    }

    private Group load(long id, boolean lock) {
        String name = db.queryForList("select name from roommate_groups where id=?" + (lock ? " for update" : ""),
                String.class, id).stream().findFirst().orElseThrow(GroupService::unavailable);
        Set<Long> confirmed = new HashSet<>();
        var members = db.query("select user_id, confirmed from group_members where group_id=? order by user_id",
                (rs, i) -> {
                    long user = rs.getLong(1);
                    if (rs.getBoolean(2)) confirmed.add(user);
                    return user;
                }, id);
        Long joined = db.queryForList("select user_id from group_applications where group_id=? and status='ACCEPTED'",
                Long.class, id).stream().findFirst().orElse(null);
        return new Group(id, name, members, confirmed, joined);
    }

    // Both discovery and final approval use the same profile and block checks.
    List<RoommateProfile> roster(List<Long> ids, boolean visible) {
        var people = profiles.findAllById(ids);
        if (people.size() != ids.size()) throw unavailable();
        for (var p : people) {
            if (p.getUser().getStatus() != AccountStatus.ACTIVE || (visible && !p.isDiscoverable())
                    || roommates.blockedEitherWay(p.getUserId()).stream().anyMatch(ids::contains)) throw unavailable();
        }
        return people.stream().sorted(Comparator.comparing(RoommateProfile::getUserId)).toList();
    }

    List<Long> matchedMembers(long id, long viewer, boolean lock) {
        Group g = load(id, lock);
        if (g.joined == null || (!g.members.contains(viewer) && g.joined != viewer)) throw unavailable();
        var ids = new ArrayList<>(g.members);
        ids.add(g.joined);
        return ids;
    }

    private Side side(RoommateProfile p) {
        return Side.of(p, students.findById(p.getUserId()).map(s -> s.getGender()).orElse(null));
    }

    private int score(Group g, long candidate) {
        if (!g.open() || g.members.contains(candidate)) throw unavailable();
        var ids = new ArrayList<>(g.members);
        ids.add(candidate);
        var people = roster(ids, true);
        Side applicant = side(people.stream().filter(p -> p.getUserId() == candidate).findFirst().orElseThrow());
        int total = 0;
        for (var member : people) {
            if (member.getUserId() == candidate) continue;
            var result = CompatibilityScorer.score(applicant, side(member));
            if (!result.compatible()) throw unavailable();
            total += result.percent();
        }
        return Math.round((float) total / g.members.size());
    }

    private static String shortName(RoommateProfile p) {
        return RoommateService.shortName(p.getUser().getDisplayName());
    }

    private static String habits(List<RoommateProfile> people) {
        String sleep = people.stream().map(p -> p.getSleepSchedule().name().toLowerCase())
                .distinct().sorted().collect(Collectors.joining(" / "));
        double clean = people.stream().mapToInt(RoommateProfile::getCleanliness).average().orElseThrow();
        double guests = people.stream().mapToInt(RoommateProfile::getGuests).average().orElseThrow();
        String study = people.stream().map(p -> p.getStudyEnvironment().name().toLowerCase())
                .distinct().sorted().collect(Collectors.joining(" / "));
        String areas = people.stream().filter(p -> !p.isAnywhereNearCollege())
                .flatMap(p -> p.getPreferredLocalities().stream()).distinct().sorted().limit(5)
                .collect(Collectors.joining(", "));
        return "Sleep " + sleep + " · Study " + study
                + " · Cleanliness %.1f/5 · Guest frequency %.1f/5".formatted(clean, guests)
                + (areas.isBlank() ? "" : " · Preferred areas include " + areas);
    }

    private List<Application> applications(Group g, long viewer) {
        var result = new ArrayList<Application>();
        db.query("select id,user_id from group_applications where group_id=? and status='PENDING' order by id",
                rs -> {
                    long id = rs.getLong(1);
                    long user = rs.getLong(2);
                    if (user != viewer && !g.members.contains(viewer)) return;
                    try {
                        int percent = score(g, user);
                        var votes = db.queryForList("select user_id from group_approvals where application_id=?", Long.class, id);
                        result.add(new Application(id, shortName(profiles.findById(user).orElseThrow()),
                                percent, votes.size(), votes.contains(viewer), user == viewer));
                    } catch (ApiException hidden) {
                        // A block or a changed dealbreaker removes this applicant from consideration.
                    }
                }, g.id);
        return result;
    }

    @Transactional(readOnly = true)
    public List<GroupView> groups(long viewer) {
        var result = new ArrayList<GroupView>();
        // Filter out unrelated private rosters before loading any profile details.
        var visible = db.queryForList("""
                select g.id from roommate_groups g
                where exists (select 1 from group_members m where m.group_id=g.id and m.user_id=?)
                   or exists (select 1 from group_applications a where a.group_id=g.id and a.status='ACCEPTED' and a.user_id=?)
                   or (not exists (select 1 from group_members m where m.group_id=g.id and not m.confirmed)
                       and not exists (select 1 from group_applications a where a.group_id=g.id and a.status='ACCEPTED'))
                order by g.id desc
                """, Long.class, viewer, viewer);
        for (long id : visible) {
            try {
                Group g = load(id, false);
                boolean own = g.members.contains(viewer);
                boolean matched = g.joined != null;
                if (!own && !g.open() && !Long.valueOf(viewer).equals(g.joined)) continue;
                var people = roster(matched ? matchedMembers(id, viewer, false) : g.members, !matched);
                String role = matched ? "MATCHED" : !own ? "VISITOR" : g.confirmed.contains(viewer) ? "MEMBER" : "INVITED";
                result.add(new GroupView(id, g.name, role, people.stream().map(GroupService::shortName).toList(),
                        g.confirmed.size(), habits(people), own || matched ? null : score(g, viewer),
                        g.open() ? applications(g, viewer) : List.of(), matched));
            } catch (ApiException hidden) {
                // Never expose a hidden profile, an incompatible group or a blocked student.
            }
        }
        return result;
    }

    @Transactional
    public long create(long viewer, String name, List<Long> invited) {
        ProfanityFilter.check(name);
        var connections = roommates.connections(viewer).stream().map(RoommateDtos.ConnectionView::userId).toList();
        if (!connections.containsAll(invited) || new HashSet<>(invited).size() != invited.size()) {
            throw ApiException.badRequest("INVALID_MEMBERS", "Choose distinct accepted connections.");
        }
        var ids = new ArrayList<>(invited);
        ids.add(viewer);
        roster(ids, true);
        checkLimit("select count(*) from roommate_groups where creator_id=? and created_at > now()-interval '1 day'", viewer);
        long id = db.queryForObject("insert into roommate_groups(creator_id,name) values (?,?) returning id",
                Long.class, viewer, name.strip());
        for (long user : ids) {
            db.update("insert into group_members(group_id,user_id,confirmed) values (?,?,?)", id, user, user == viewer);
        }
        return id;
    }

    private void checkLimit(String sql, long user) {
        if (db.queryForObject(sql, Integer.class, user) >= RoommateService.MAX_REQUESTS_PER_DAY) {
            throw ApiException.conflict("GROUP_LIMIT", "Daily group limit reached. Please try again tomorrow.");
        }
    }

    @Transactional
    public void act(long id, long viewer, String action, Long application) {
        Group g = load(id, true);
        if (g.joined != null) throw unavailable();
        boolean member = g.members.contains(viewer);
        switch (action) {
            case "confirm" -> {
                if (!member) throw unavailable();
                roster(g.members, true);
                db.update("update group_members set confirmed=true where group_id=? and user_id=?", id, viewer);
            }
            case "close" -> {
                if (!member) throw unavailable();
                // The roster is fixed. Declining an invite or leaving cancels the proposal.
                db.update("delete from roommate_groups where id=?", id);
            }
            case "apply" -> {
                score(g, viewer);
                checkLimit("select count(*) from group_applications where user_id=? and created_at > now()-interval '1 day'", viewer);
                if (db.update("insert into group_applications(group_id,user_id) values (?,?) on conflict do nothing",
                        id, viewer) == 0) throw ApiException.conflict("ALREADY_APPLIED", "You already asked to join.");
            }
            case "accept", "decline", "withdraw" -> {
                Long applicant = db.queryForList("select user_id from group_applications where id=? and group_id=? and status='PENDING'",
                        Long.class, application, id).stream().findFirst().orElseThrow(GroupService::unavailable);
                if (action.equals("withdraw") ? applicant != viewer : !member) throw unavailable();
                if (!action.equals("accept")) {
                    db.update("update group_applications set status='CLOSED' where id=?", application);
                    return;
                }
                score(g, applicant);
                db.update("insert into group_approvals values (?,?) on conflict do nothing", application, viewer);
                if (db.queryForObject("select count(*) from group_approvals where application_id=?", Integer.class, application)
                        == g.members.size()) {
                    db.update("update group_applications set status=case when id=? then 'ACCEPTED' else 'CLOSED' end where group_id=? and status='PENDING'",
                            application, id);
                }
            }
            default -> throw ApiException.badRequest("UNKNOWN_ACTION", "Unknown group action.");
        }
    }
}
