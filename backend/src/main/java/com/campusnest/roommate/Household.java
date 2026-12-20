package com.campusnest.roommate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.campusnest.auth.UserAccount;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** B17: students who live, or will live, together. Others can ask to join while it has open spots. */
@Entity
@Table(name = "households")
public class Household {

    public static final int MAX_MEMBERS = 6;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(length = 100)
    private String locality;

    @Column(name = "rent_per_person")
    private Integer rentPerPerson;

    @Column(name = "open_spots", nullable = false)
    private int openSpots;

    @Column(length = 300)
    private String about;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "household", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("joinedAt ASC")
    private List<HouseholdMember> members = new ArrayList<>();

    protected Household() {
    }

    Household(String name) {
        this.name = name;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    void update(String name, String locality, Integer rentPerPerson, int openSpots, String about) {
        this.name = name.trim();
        this.locality = blankToNull(locality);
        this.rentPerPerson = rentPerPerson;
        this.openSpots = openSpots;
        this.about = blankToNull(about);
        this.updatedAt = Instant.now();
    }

    void addMember(UserAccount user) {
        members.add(new HouseholdMember(this, user));
        this.updatedAt = Instant.now();
    }

    void removeMember(Long userId) {
        members.removeIf(m -> m.getUser().getId().equals(userId));
        this.updatedAt = Instant.now();
    }

    /** Someone joined: one open spot fewer (never below zero). */
    void spotTaken() {
        this.openSpots = Math.max(0, openSpots - 1);
    }

    boolean hasMember(Long userId) {
        return members.stream().anyMatch(m -> m.getUser().getId().equals(userId));
    }

    List<Long> memberIds() {
        return members.stream().map(m -> m.getUser().getId()).toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getLocality() {
        return locality;
    }

    public Integer getRentPerPerson() {
        return rentPerPerson;
    }

    public int getOpenSpots() {
        return openSpots;
    }

    public String getAbout() {
        return about;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<HouseholdMember> getMembers() {
        return members;
    }
}
