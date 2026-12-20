package com.campusnest.agreement;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.campusnest.agreement.AgreementCompiler.Clause;
import com.campusnest.auth.UserAccount;
import com.campusnest.roommate.Household;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** B18: house rules for a pair of connected students or a household, edited together (see V14). */
@Entity
@Table(name = "agreements")
public class Agreement {

    public static final int MAX_CLAUSES = 40;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "household_id")
    private Household household;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false)
    private int revision;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private UserAccount createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private UserAccount updatedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ManyToMany
    @JoinTable(name = "agreement_parties", joinColumns = @JoinColumn(name = "agreement_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<UserAccount> parties = new LinkedHashSet<>();

    @OneToMany(mappedBy = "agreement", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<AgreementClause> clauses = new ArrayList<>();

    @OneToMany(mappedBy = "agreement", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("signedAt ASC")
    private List<AgreementSignature> signatures = new ArrayList<>();

    @Column(name = "signatures_cleared_at")
    private Instant signaturesClearedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "signatures_cleared_by")
    private UserAccount signaturesClearedBy;

    protected Agreement() {
    }

    Agreement(Household household, String title, List<UserAccount> parties, UserAccount createdBy) {
        this.household = household;
        this.title = title;
        this.parties.addAll(parties);
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
        this.revision = 1;
    }

    /**
     * Every change goes through here: a new revision, so stale edits can be detected, and every signature is
     * cleared (B19): a signature covers one exact text only.
     */
    void touch(UserAccount by) {
        this.revision++;
        this.updatedBy = by;
        this.updatedAt = Instant.now();
        if (!signatures.isEmpty()) {
            signatures.clear();
            this.signaturesClearedAt = updatedAt;
            this.signaturesClearedBy = by;
        }
    }

    void sign(UserAccount user, String typedName, String textHash) {
        signatures.add(new AgreementSignature(this, user, revision, typedName, textHash));
    }

    boolean withdrawSignature(Long userId) {
        return signatures.removeIf(s -> s.getUser().getId().equals(userId));
    }

    boolean signedBy(Long userId) {
        return signatures.stream().anyMatch(s -> s.getUser().getId().equals(userId));
    }

    /** Replaces the generated clauses; clauses the parties added themselves stay, after them. */
    void replaceGenerated(List<Clause> generated) {
        List<AgreementClause> custom = clauses.stream().filter(c -> c.getCategory() == AgreementCompiler.ClauseCategory.CUSTOM).toList();
        clauses.clear();
        generated.forEach(c -> clauses.add(new AgreementClause(this, clauses.size() + 1, c)));
        for (AgreementClause c : custom) {
            clauses.add(new AgreementClause(this, clauses.size() + 1,
                    new Clause(c.getCategory(), c.getTitle(), c.getText(), null, c.isNeedsDiscussion())));
        }
    }

    AgreementClause addCustom(String title, String text) {
        AgreementClause c = new AgreementClause(this, clauses.size() + 1,
                new Clause(AgreementCompiler.ClauseCategory.CUSTOM, title, text, null, true));
        clauses.add(c);
        return c;
    }

    void removeClause(AgreementClause clause) {
        clauses.remove(clause);
        for (int i = 0; i < clauses.size(); i++) {
            clauses.get(i).moveTo(i + 1);
        }
    }

    void setParties(List<UserAccount> users) {
        parties.clear();
        parties.addAll(users);
    }

    void rename(String title) {
        this.title = title.trim();
    }

    boolean hasParty(Long userId) {
        return parties.stream().anyMatch(u -> u.getId().equals(userId));
    }

    public Long getId() {
        return id;
    }

    public Household getHousehold() {
        return household;
    }

    public String getTitle() {
        return title;
    }

    public int getRevision() {
        return revision;
    }

    public UserAccount getUpdatedBy() {
        return updatedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Set<UserAccount> getParties() {
        return parties;
    }

    public List<AgreementClause> getClauses() {
        return clauses;
    }

    public List<AgreementSignature> getSignatures() {
        return signatures;
    }

    public Instant getSignaturesClearedAt() {
        return signaturesClearedAt;
    }

    public UserAccount getSignaturesClearedBy() {
        return signaturesClearedBy;
    }
}
