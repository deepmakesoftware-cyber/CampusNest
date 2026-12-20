package com.campusnest.recovery;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RecoveryDismissalRepository extends JpaRepository<RecoveryDismissal, RecoveryDismissal.Key> {

    List<RecoveryDismissal> findByIdStudentId(Long studentId);
}
