package com.campusnest.agreement;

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

/** B19: one party's electronic acknowledgement of one exact version of an agreement (see V15). */
@Entity
@Table(name = "agreement_signatures")
public class AgreementSignature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "agreement_id")
    private Agreement agreement;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private UserAccount user;

    @Column(nullable = false)
    private int revision;

    @Column(name = "typed_name", nullable = false, length = 100)
    private String typedName;

    @Column(name = "text_hash", nullable = false, length = 64)
    private String textHash;

    @Column(name = "signed_at", nullable = false)
    private Instant signedAt;

    protected AgreementSignature() {
    }

    AgreementSignature(Agreement agreement, UserAccount user, int revision, String typedName, String textHash) {
        this.agreement = agreement;
        this.user = user;
        this.revision = revision;
        this.typedName = typedName;
        this.textHash = textHash;
        this.signedAt = Instant.now();
    }

    public UserAccount getUser() {
        return user;
    }

    public int getRevision() {
        return revision;
    }

    public String getTypedName() {
        return typedName;
    }

    public String getTextHash() {
        return textHash;
    }

    public Instant getSignedAt() {
        return signedAt;
    }
}
