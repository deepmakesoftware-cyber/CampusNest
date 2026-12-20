package com.campusnest.roommate;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface HouseholdRepository extends JpaRepository<Household, Long> {

    @Query("select m.household from HouseholdMember m where m.user.id = :userId")
    Optional<Household> findByMember(Long userId);

    @Query("select h from Household h where h.openSpots > 0")
    List<Household> findWithOpenSpots();
}
