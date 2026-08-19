package com.mint.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntryEntity {

    @Id
    private UUID id;

    @Column(name = "ledger_transaction_id", nullable = false)
    private UUID ledgerTransactionId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "posted_at", nullable = false)
    private Instant postedAt;

    protected LedgerEntryEntity() {}

    public LedgerEntryEntity(UUID id, UUID ledgerTransactionId, UUID accountId, String currency, BigDecimal amount, Instant postedAt) {
        this.id = id;
        this.ledgerTransactionId = ledgerTransactionId;
        this.accountId = accountId;
        this.currency = currency;
        this.amount = amount;
        this.postedAt = postedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getLedgerTransactionId() {
        return ledgerTransactionId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Instant getPostedAt() {
        return postedAt;
    }
}
