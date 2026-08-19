package com.mint.domain.account;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A single-currency account. Every user account has exactly one base
 * currency; a user who wants to hold EUR and USD owns two separate
 * {@link Account}s (see {@code com.mint.domain.user.User}).
 *
 * <p>{@code balance} is a <em>materialized</em> value, not a live sum over
 * ledger entries: on the hot path (an API caller checking their balance)
 * summing every historical entry for a busy account does not scale.
 * Instead the balance is kept in lockstep with the ledger by updating both
 * in the same database transaction (see {@code
 * infrastructure.persistence.adapter.JpaAccountRepositoryAdapter}), and the
 * reconciliation job independently recomputes the true balance from ledger
 * entries and reports any drift (see {@code com.mint.domain.reconciliation}
 * and {@code DECISIONS.md#materialized-balance}).
 *
 * <p>{@code version} backs optimistic concurrency control: the persistence
 * adapter updates a row with {@code WHERE id = ? AND version = ?} and
 * treats zero rows affected as a lost race, to be retried by the caller.
 * See {@code DECISIONS.md#optimistic-locking} for why optimistic locking
 * was chosen over pessimistic row locks.
 */
public final class Account {

    private final UUID id;
    private final UUID ownerId;
    private final AccountType type;
    private final Currency currency;
    private final AccountStatus status;
    private final Money balance;
    private final long version;
    private final Instant createdAt;

    private Account(
            UUID id,
            UUID ownerId,
            AccountType type,
            Currency currency,
            AccountStatus status,
            Money balance,
            long version,
            Instant createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.type = type;
        this.currency = currency;
        this.status = status;
        this.balance = balance;
        this.version = version;
        this.createdAt = createdAt;
    }

    public static Account open(UUID id, UUID ownerId, AccountType type, Currency currency, Instant createdAt) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(createdAt, "createdAt");
        if (type == AccountType.CUSTOMER && ownerId == null) {
            throw new IllegalArgumentException("A CUSTOMER account must have an ownerId");
        }
        if (type != AccountType.CUSTOMER && ownerId != null) {
            throw new IllegalArgumentException("A %s account must not have an ownerId".formatted(type));
        }
        return new Account(id, ownerId, type, currency, AccountStatus.ACTIVE, Money.zero(currency), 0L, createdAt);
    }

    /** Reconstructs an account snapshot as read from storage (arbitrary balance/version). */
    public static Account reconstitute(
            UUID id,
            UUID ownerId,
            AccountType type,
            Currency currency,
            AccountStatus status,
            Money balance,
            long version,
            Instant createdAt) {
        return new Account(id, ownerId, type, currency, status, balance, version, createdAt);
    }

    /**
     * Applies one signed ledger amount to this account's balance, returning a
     * new {@link Account} snapshot with the balance updated and version
     * incremented. Rejects the change if the account isn't active, or if it
     * would take a non-overdraftable account negative — in both cases the
     * caller has a bug (this should have been checked before ever
     * constructing the ledger transaction) or is racing a concurrent
     * modification the version check will separately catch.
     */
    public Account applyEntry(Money signedAmount) {
        Objects.requireNonNull(signedAmount, "signedAmount");
        if (signedAmount.currency() != currency) {
            throw new IllegalArgumentException(
                    "Cannot apply %s entry to a %s account".formatted(signedAmount.currency(), currency));
        }
        if (status != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException(id, status);
        }
        Money newBalance = balance.add(signedAmount);
        if (newBalance.isNegative() && !type.allowsNegativeBalance()) {
            throw new InsufficientFundsException(id, balance, signedAmount);
        }
        return new Account(id, ownerId, type, currency, status, newBalance, version + 1, createdAt);
    }

    public Account freeze() {
        return new Account(id, ownerId, type, currency, AccountStatus.FROZEN, balance, version, createdAt);
    }

    public UUID id() {
        return id;
    }

    public UUID ownerId() {
        return ownerId;
    }

    public AccountType type() {
        return type;
    }

    public Currency currency() {
        return currency;
    }

    public AccountStatus status() {
        return status;
    }

    public Money balance() {
        return balance;
    }

    public long version() {
        return version;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
