package com.campusnest.commute;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** B9: a station's place on a line (V17). Reference data. */
@Entity
@Table(name = "rail_line_stops")
public class RailLineStop {

    @Id
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "line_code")
    private RailLine line;

    @Column(nullable = false)
    private int seq;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id")
    private Station station;

    protected RailLineStop() {
    }

    public int getSeq() {
        return seq;
    }

    public Station getStation() {
        return station;
    }
}
