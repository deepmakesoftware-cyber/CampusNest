package com.campusnest.commute;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** B9: the planner's waiting and walking assumptions (one row, id 1), editable by an administrator. */
@Entity
@Table(name = "rail_settings")
public class RailSettings {

    @Id
    private Integer id;

    @Column(name = "first_wait_minutes", nullable = false)
    private int firstWaitMinutes;

    @Column(name = "change_minutes", nullable = false)
    private int changeMinutes;

    @Column(name = "max_walk_minutes", nullable = false)
    private int maxWalkMinutes;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by")
    private Long updatedBy;

    protected RailSettings() {
    }

    public void update(int firstWait, int change, int maxWalk, Long by) {
        this.firstWaitMinutes = firstWait;
        this.changeMinutes = change;
        this.maxWalkMinutes = maxWalk;
        this.updatedBy = by;
        this.updatedAt = Instant.now();
    }

    public RailNetwork.Settings toSettings() {
        return new RailNetwork.Settings(firstWaitMinutes, changeMinutes, maxWalkMinutes);
    }
}
