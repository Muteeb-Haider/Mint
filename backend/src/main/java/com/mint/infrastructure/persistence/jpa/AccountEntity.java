package com.mint.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA row mapping for {@code accounts}. {@code version} is annotated
 * {@link Version}: Hibernate issues {@code UPDATE ... WHERE id = ? AND
 * version = ?} and throws {@link jakarta.persistence.OptimisticLockException}
 * when zero rows are affected, which {@code JpaAccountRepositoryAdapter}
 * translates to the port's {@code OptimisticLockConflictException}. This is
 * the same compare-and-swap contract {@code InMemoryAccountRepository}
 * implements by hand — here Hibernate provides it.
 */
@Entity
@Table(name = "accounts")
public class AccountEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(name = "type", nullable = false, length = 32)
    private String type;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal balance;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AccountEntity() {}

    public AccountEntity(UUID id, UUID ownerId, String type, String currency, String status, BigDecimal balance, long version, Instant createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.type = type;
        this.currency = currency;
        this.status = status;
        this.balance = balance;
        this.version = version;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getType() {
        return type;
    }

    public String getCurrency() {
        return currency;
    }

    public String getStatus() {
        return status;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
