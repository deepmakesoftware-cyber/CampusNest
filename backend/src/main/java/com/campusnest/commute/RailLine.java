package com.campusnest.commute;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** B9: one service pattern of a suburban line (e.g. Central line CSMT - Karjat), stops in running order (V17). */
@Entity
@Table(name = "rail_lines")
public class RailLine {

    @Id
    private String code;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "minutes_per_stop", nullable = false, precision = 3, scale = 1)
    private BigDecimal minutesPerStop;

    @Column(name = "forward_terminus", length = 100)
    private String forwardTerminus;

    @OneToMany(mappedBy = "line", fetch = FetchType.LAZY)
    @OrderBy("seq")
    private List<RailLineStop> stops = new ArrayList<>();

    protected RailLine() {
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public BigDecimal getMinutesPerStop() {
        return minutesPerStop;
    }

    public void setMinutesPerStop(BigDecimal minutesPerStop) {
        this.minutesPerStop = minutesPerStop;
    }

    public String getForwardTerminus() {
        return forwardTerminus;
    }

    public List<RailLineStop> getStops() {
        return stops;
    }
}
