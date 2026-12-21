package com.campusnest.commute;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RailSegmentTimeRepository extends JpaRepository<RailSegmentTime, Long> {

    Optional<RailSegmentTime> findByStationAAndStationB(Long stationA, Long stationB);
}
