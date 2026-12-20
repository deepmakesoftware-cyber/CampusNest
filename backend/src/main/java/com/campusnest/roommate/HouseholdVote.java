package com.campusnest.roommate;

import java.time.Instant;

import com.campusnest.auth.UserAccount;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "household_votes")
public class HouseholdVote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id")
    private HouseholdRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private UserAccount member;

    @Column(nullable = false)
    private boolean approve;

    @Column(name = "voted_at", nullable = false)
    private Instant votedAt;

    protected HouseholdVote() {
    }

    HouseholdVote(HouseholdRequest request, UserAccount member, boolean approve) {
        this.request = request;
        this.member = member;
        this.approve = approve;
        this.votedAt = Instant.now();
    }

    void change(boolean approve) {
        this.approve = approve;
        this.votedAt = Instant.now();
    }

    public UserAccount getMember() {
        return member;
    }

    public boolean isApprove() {
        return approve;
    }
}
