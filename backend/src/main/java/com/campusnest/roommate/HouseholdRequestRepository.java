package com.campusnest.roommate;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.campusnest.roommate.HouseholdRequest.Kind;
import com.campusnest.roommate.HouseholdRequest.Status;

public interface HouseholdRequestRepository extends JpaRepository<HouseholdRequest, Long> {

    List<HouseholdRequest> findByHouseholdIdAndStatusOrderByCreatedAtAsc(Long householdId, Status status);

    List<HouseholdRequest> findByStudentIdAndStatus(Long studentId, Status status);

    List<HouseholdRequest> findByStudentIdAndKindOrderByCreatedAtDesc(Long studentId, Kind kind);

    boolean existsByHouseholdIdAndStudentIdAndStatus(Long householdId, Long studentId, Status status);

    long countByStudentIdAndKindAndCreatedAtAfter(Long studentId, Kind kind, Instant since);
}
