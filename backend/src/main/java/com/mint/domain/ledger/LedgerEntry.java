package com.mint.domain.ledger;

import com.mint.domain.money.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A single, immutable line in the double-entry ledger.
 *
 * <p>MINT represents each entry as a <em>signed</em> {@link Money} amount
 * against one account — positive increases that account's balance, negative
 * decreases it — rather than traditional separate debit/credit columns.
 * This is functionally equivalent for a transfer ledger where every account
 * is the same "kind" (no distinction between asset/liability/equity normal
 * balances is needed): the invariant we care about, "entries belonging to
 * one transaction sum to zero per currency", is simpler to state and check
 * with signed amounts than with debit/credit column conventions that would
 * otherwise need per-account-type sign flipping. See DECISIONS.md.
 *
 * <p>Entries are never mutated or deleted once posted. Correcting a mistake
 * means posting a new, balanced reversal transaction (see
 * {@link LedgerTransaction#reverse}).
 */
public record LedgerEntry(UUID id, UUID ledgerTransactionId, UUID accountId, Money amount, Instant postedAt) {

    public LedgerEntry {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ledgerTransactionId, "ledgerTransactionId");
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(postedAt, "postedAt");
        if (amount.isZero()) {
            throw new IllegalArgumentException("A ledger entry must not be for a zero amount");
        }
    }
}
