package com.campusnest.roommate;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.auth.AccountStatus;
import com.campusnest.auth.Role;
import com.campusnest.common.Names;
import com.campusnest.common.error.ApiException;
import com.campusnest.roommate.CompatibilityScorer.Side;
import com.campusnest.roommate.ConflictSimulator.Habits;
import com.campusnest.roommate.ConflictSimulator.Simulation;
import com.campusnest.roommate.HouseholdRequest.Status;
import com.campusnest.roommate.RoommateDtos.PersonPreview;
import com.campusnest.roommate.RoommateTypes.RequestStatus;
import com.campusnest.roommate.RoommateTypes.SleepSchedule;
import com.campusnest.roommate.RoommateTypes.StudyEnvironment;
import com.campusnest.student.StudentProfile;
import com.campusnest.student.StudentProfileRepository;

/**
 * B20: simulates a week with another student. Only for someone the viewer can already see the habits of: a roommate
 * connection, a fellow household member, a student with a pending request involving the viewer's household (either
 * way), or a compatible student in the viewer's matches. Uses only the habits already shown in those places.
 */
@Service
public class ConflictSimulationService {

    /** The viewer's own "what if" changes; null fields keep the saved profile. */
    public record WhatIf(SleepSchedule sleep, StudyEnvironment study, Integer guests, Integer cleanliness) {

        boolean any() {
            return sleep != null || study != null || guests != null || cleanliness != null;
        }
    }

    public record SimulationView(PersonPreview other, boolean whatIfApplied, Simulation simulation) {
    }

    private final RoommateProfileRepository profiles;
    private final RoommateRequestRepository connections;
    private final RoommateBlockRepository blocks;
    private final HouseholdRepository households;
    private final HouseholdRequestRepository householdRequests;
    private final StudentProfileRepository studentProfiles;

    public ConflictSimulationService(RoommateProfileRepository profiles, RoommateRequestRepository connections,
            RoommateBlockRepository blocks, HouseholdRepository households, HouseholdRequestRepository householdRequests,
            StudentProfileRepository studentProfiles) {
        this.profiles = profiles;
        this.connections = connections;
        this.blocks = blocks;
        this.households = households;
        this.householdRequests = householdRequests;
        this.studentProfiles = studentProfiles;
    }

    @Transactional(readOnly = true)
    public SimulationView simulate(Long viewerId, Long otherId, WhatIf whatIf) {
        if (viewerId.equals(otherId)) {
            throw ApiException.badRequest("INVALID_REQUEST", "Choose another student to simulate a week with.");
        }
        if (whatIf.guests() != null && (whatIf.guests() < 1 || whatIf.guests() > 5)
                || whatIf.cleanliness() != null && (whatIf.cleanliness() < 1 || whatIf.cleanliness() > 5)) {
            throw ApiException.badRequest("INVALID_WHAT_IF", "Guests and cleanliness go from 1 to 5.");
        }
        RoommateProfile mine = profiles.findById(viewerId).orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                "ROOMMATE_PROFILE_REQUIRED", "Create your roommate profile first, so the simulation knows your habits."));
        RoommateProfile theirs = profiles.findById(otherId)
                .filter(p -> p.getUser().getStatus() == AccountStatus.ACTIVE && p.getUser().getRole() == Role.STUDENT)
                .filter(p -> !blocked(viewerId, otherId))
                .filter(p -> allowed(mine, p))
                .orElseThrow(() -> ApiException.notFound("STUDENT_NOT_FOUND", "This student is not available for a simulation."));

        StudentProfile theirStudent = studentProfiles.findById(otherId).orElse(null);
        Habits me = Habits.of(Names.shortName(mine.getUser().getDisplayName()), mine)
                .with(whatIf.sleep(), whatIf.study(), whatIf.guests(), whatIf.cleanliness());
        Habits other = Habits.of(Names.shortName(theirs.getUser().getDisplayName()), theirs);
        return new SimulationView(RoommateService.preview(theirs, theirStudent), whatIf.any(), ConflictSimulator.simulate(me, other));
    }

    private boolean blocked(Long a, Long b) {
        return blocks.findInvolving(a).stream()
                .anyMatch(x -> x.getBlocker().getId().equals(b) || x.getBlocked().getId().equals(b));
    }

    private boolean allowed(RoommateProfile mine, RoommateProfile theirs) {
        Long me = mine.getUserId();
        Long other = theirs.getUserId();
        boolean connected = connections.findActiveBetween(me, other).stream()
                .anyMatch(r -> r.getStatus() == RequestStatus.ACCEPTED);
        if (connected) {
            return true;
        }
        Optional<Household> myHousehold = households.findByMember(me);
        if (myHousehold.isPresent() && (myHousehold.get().hasMember(other)
                || householdRequests.existsByHouseholdIdAndStudentIdAndStatus(myHousehold.get().getId(), other, Status.PENDING))) {
            return true;
        }
        Optional<Household> theirHousehold = households.findByMember(other);
        if (theirHousehold.isPresent() && (theirHousehold.get().getOpenSpots() > 0
                || householdRequests.existsByHouseholdIdAndStudentIdAndStatus(theirHousehold.get().getId(), me, Status.PENDING))
                && compatible(mine, theirs)) {
            return true; // a member of a household the viewer can browse or has asked to join
        }
        // Someone who appears in the viewer's matches.
        return mine.isDiscoverable() && theirs.isDiscoverable() && compatible(mine, theirs);
    }

    private boolean compatible(RoommateProfile a, RoommateProfile b) {
        return CompatibilityScorer.score(side(a), side(b)).compatible();
    }

    private Side side(RoommateProfile p) {
        return Side.of(p, studentProfiles.findById(p.getUserId()).map(StudentProfile::getGender).orElse(null));
    }
}
