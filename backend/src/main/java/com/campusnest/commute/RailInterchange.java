package com.campusnest.commute;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** B9: two stations that are one interchange for passengers (e.g. Dadar Central / Western). Reference data. */
@Entity
@Table(name = "rail_interchanges")
public class RailInterchange {

    @Id
    private Long id;

    @Column(name = "station_a", nullable = false)
    private Long stationA;

    @Column(name = "station_b", nullable = false)
    private Long stationB;

    @Column(name = "walk_minutes", nullable = false)
    private int walkMinutes;

    protected RailInterchange() {
    }

    public Long getStationA() {
        return stationA;
    }

    public Long getStationB() {
        return stationB;
    }

    public int getWalkMinutes() {
        return walkMinutes;
    }
}
