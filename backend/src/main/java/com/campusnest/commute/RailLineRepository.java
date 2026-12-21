package com.campusnest.commute;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RailLineRepository extends JpaRepository<RailLine, String> {

    @Query("select distinct l from RailLine l left join fetch l.stops s left join fetch s.station order by l.sortOrder")
    List<RailLine> findAllWithStops();
}
