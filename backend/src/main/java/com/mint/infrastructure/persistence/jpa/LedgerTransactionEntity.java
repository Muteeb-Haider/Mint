package com.mint.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** JPA row mapping for {@code ledger_transactions}. No update methods are exposed — see the append-only ledger design. */
@Entity
@Table(name = "ledger_transactions")
public class LedgerTransactionEntity {

    @Id
    private UUID id;

    @Column(name = "type", nullable = false, length = 16)
    private String type;

    @Column(name = "reference", nullable = false)
    private String reference;

    @Column(name = "reversal_of_transaction_id")
    private UUID reversalOfTransactionId;

    @Column(name = "posted_at", nullable = false)
    private Instant postedAt;

    protected LedgerTransactionEntity() {}

    public LedgerTransactionEntity(UUID id, String type, String reference, UUID reversalOfTransactionId, Instant postedAt) {
        this.id = id;
        this.type = type;
        this.reference = reference;
        this.reversalOfTransactionId = reversalOfTransactionId;
        this.postedAt = postedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public String getReference() {
        return reference;
    }

    public UUID getReversalOfTransactionId() {
        return reversalOfTransactionId;
    }

    public Instant getPostedAt() {
        return postedAt;
    }
}
