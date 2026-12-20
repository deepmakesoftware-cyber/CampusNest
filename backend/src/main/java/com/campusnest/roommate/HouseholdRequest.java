package com.campusnest.roommate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.campusnest.auth.UserAccount;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/** An invitation into a household, or a request to join one (see V13 for the rules). */
@Entity
@Table(name = "household_requests")
public class HouseholdRequest {

    public enum Kind {
        INVITE,
        JOIN
    }

    public enum Status {
        PENDING,
        ACCEPTED,
        DECLINED,
        WITHDRAWN,
        /** closed by a change elsewhere: the household filled up or dissolved, or the student joined another */
        CANCELLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id")
    private Household household;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Kind kind;

    /** Who would join: the invitee, or the student asking. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private UserAccount student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invited_by")
    private UserAccount invitedBy;

    @Column(length = 500)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<HouseholdVote> votes = new ArrayList<>();

    protected HouseholdRequest() {
    }

    HouseholdRequest(Household household, Kind kind, UserAccount student, UserAccount invitedBy, String message) {
        this.household = household;
        this.kind = kind;
        this.student = student;
        this.invitedBy = invitedBy;
        this.message = message == null || message.isBlank() ? null : message.trim();
        this.status = Status.PENDING;
        this.createdAt = Instant.now();
    }

    void close(Status status) {
        this.status = status;
        this.decidedAt = Instant.now();
    }

    /** Records (or changes) a member's vote on a join request. */
    void vote(UserAccount member, boolean approve) {
        votes.stream().filter(v -> v.getMember().getId().equals(member.getId())).findFirst()
                .ifPresentOrElse(v -> v.change(approve), () -> votes.add(new HouseholdVote(this, member, approve)));
    }

    public Long getId() {
        return id;
    }

    public Household getHousehold() {
        return household;
    }

    public Kind getKind() {
        return kind;
    }

    public UserAccount getStudent() {
        return student;
    }

    public UserAccount getInvitedBy() {
        return invitedBy;
    }

    public String getMessage() {
        return message;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public List<HouseholdVote> getVotes() {
        return votes;
    }
}
