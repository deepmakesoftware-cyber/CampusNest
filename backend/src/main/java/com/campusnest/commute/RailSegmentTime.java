package com.campusnest.commute;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** B9: a measured time between two neighbouring stations, set by an administrator (stationA < stationB). */
@Entity
@Table(name = "rail_segment_times")
public class RailSegmentTime {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "station_a", nullable = false)
    private Long stationA;

    @Column(name = "station_b", nullable = false)
    private Long stationB;

    @Column(nullable = false, precision = 3, scale = 1)
    private BigDecimal minutes;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by")
    private Long updatedBy;

    protected RailSegmentTime() {
    }

    public RailSegmentTime(long a, long b, BigDecimal minutes, Long by) {
        this.stationA = Math.min(a, b);
        this.stationB = Math.max(a, b);
        set(minutes, by);
    }

    public void set(BigDecimal minutes, Long by) {
        this.minutes = minutes;
        this.updatedBy = by;
        this.updatedAt = Instant.now();
    }

    public Long getStationA() {
        return stationA;
    }

    public Long getStationB() {
        return stationB;
    }

    public BigDecimal getMinutes() {
        return minutes;
    }
}
