package com.campusnest.agreement;

import com.campusnest.agreement.AgreementCompiler.Clause;
import com.campusnest.agreement.AgreementCompiler.ClauseCategory;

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
import jakarta.persistence.Table;

@Entity
@Table(name = "agreement_clauses")
public class AgreementClause {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "agreement_id")
    private Agreement agreement;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ClauseCategory category;

    @Column(nullable = false, length = 80)
    private String title;

    @Column(nullable = false, length = 600)
    private String text;

    @Column(length = 300)
    private String basis;

    @Column(name = "needs_discussion", nullable = false)
    private boolean needsDiscussion;

    @Column(nullable = false)
    private boolean edited;

    protected AgreementClause() {
    }

    AgreementClause(Agreement agreement, int position, Clause c) {
        this.agreement = agreement;
        this.position = position;
        this.category = c.category();
        this.title = c.title();
        this.text = c.text();
        this.basis = c.basis();
        this.needsDiscussion = c.needsDiscussion();
    }

    /** Returns true if anything changed. */
    boolean update(String title, String text, boolean needsDiscussion) {
        boolean wordsChanged = !this.title.equals(title.trim()) || !this.text.equals(text.trim());
        boolean changed = wordsChanged || this.needsDiscussion != needsDiscussion;
        this.title = title.trim();
        this.text = text.trim();
        this.needsDiscussion = needsDiscussion;
        this.edited = this.edited || wordsChanged;
        return changed;
    }

    void moveTo(int position) {
        this.position = position;
    }

    public Long getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public ClauseCategory getCategory() {
        return category;
    }

    public String getTitle() {
        return title;
    }

    public String getText() {
        return text;
    }

    public String getBasis() {
        return basis;
    }

    public boolean isNeedsDiscussion() {
        return needsDiscussion;
    }

    public boolean isEdited() {
        return edited;
    }
}
