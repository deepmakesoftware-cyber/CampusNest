package com.campusnest.mail;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One email CampusNest sent (or, without SMTP, would have sent). See V18. */
@Entity
@Table(name = "email_outbox")
public class OutboxEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "to_address", nullable = false, length = 254)
    private String toAddress;

    @Column(nullable = false, length = 200)
    private String subject;

    // Kept only when there is no SMTP server; it contains a one-time link.
    @Column(columnDefinition = "text")
    private String body;

    @Column(nullable = false, length = 20)
    private String purpose;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(length = 300)
    private String failure;

    protected OutboxEmail() {
    }

    OutboxEmail(String toAddress, String subject, String body, String purpose) {
        this.toAddress = toAddress;
        this.subject = subject;
        this.body = body;
        this.purpose = purpose;
        this.createdAt = Instant.now();
    }

    void markSent() {
        this.sentAt = Instant.now();
    }

    void markFailed(String reason) {
        this.failure = reason.length() > 300 ? reason.substring(0, 300) : reason;
    }

    public Long getId() {
        return id;
    }

    public String getToAddress() {
        return toAddress;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public String getPurpose() {
        return purpose;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public String getFailure() {
        return failure;
    }
}
