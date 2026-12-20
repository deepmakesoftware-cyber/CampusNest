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
@Table(name = "household_members")
public class HouseholdMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id")
    private Household household;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private UserAccount user;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    protected HouseholdMember() {
    }

    HouseholdMember(Household household, UserAccount user) {
        this.household = household;
        this.user = user;
        this.joinedAt = Instant.now();
    }

    public Household getHousehold() {
        return household;
    }

    public UserAccount getUser() {
        return user;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }
}
