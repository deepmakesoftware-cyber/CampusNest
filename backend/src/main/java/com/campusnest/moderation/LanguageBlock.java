package com.campusnest.moderation;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One refused text (B13). The text itself is not kept: only who, where ("message", "review"…) and the matched term. */
@Entity
@Table(name = "language_blocks")
public class LanguageBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 40)
    private String area;

    @Column(nullable = false, length = 60)
    private String term;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LanguageBlock() {
    }

    LanguageBlock(Long userId, String area, String term) {
        this.userId = userId;
        this.area = area;
        this.term = term;
        this.createdAt = Instant.now();
    }

    public Long getUserId() {
        return userId;
    }

    public String getArea() {
        return area;
    }

    public String getTerm() {
        return term;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
