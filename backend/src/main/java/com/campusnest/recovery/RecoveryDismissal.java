package com.campusnest.recovery;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A student hid a recovery alert about one listing; it reappears if the listing changes again later. */
@Entity
@Table(name = "recovery_dismissals")
public class RecoveryDismissal {

    @Embeddable
    public record Key(@Column(name = "student_id") Long studentId, @Column(name = "listing_id") Long listingId)
            implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "dismissed_at", nullable = false)
    private Instant dismissedAt;

    protected RecoveryDismissal() {
    }

    RecoveryDismissal(Long studentId, Long listingId) {
        this.id = new Key(studentId, listingId);
        this.dismissedAt = Instant.now();
    }

    void renew() {
        this.dismissedAt = Instant.now();
    }

    public Key getId() {
        return id;
    }

    public Instant getDismissedAt() {
        return dismissedAt;
    }
}
