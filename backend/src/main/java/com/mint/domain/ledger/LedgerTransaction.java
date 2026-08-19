package com.mint.domain.ledger;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A balanced group of {@link LedgerEntry} lines that together record one
 * business event (a transfer, a reversal, a manual adjustment).
 *
 * <p>The only way to obtain a {@link LedgerTransaction} is {@link #of}, which
 * validates that entries sum to zero <em>within each currency present</em>
 * before the object can exist. A cross-currency transfer therefore always
 * involves at least two currency groups plus a system clearing account that
 * appears in both (see {@code com.mint.domain.account.SystemAccountType})
 * — the ledger never nets EUR against USD directly, because "1 EUR + -1 USD
 * = 0" is not a meaningful statement about money.
 */
public final class LedgerTransaction {

    private final UUID id;
    private final LedgerTransactionType type;
    private final String reference;
    private final UUID reversalOfTransactionId;
    private final Instant postedAt;
    private final List<LedgerEntry> entries;

    private LedgerTransaction(
            UUID id,
            LedgerTransactionType type,
            String reference,
            UUID reversalOfTransactionId,
            Instant postedAt,
            List<LedgerEntry> entries) {
        this.id = id;
        this.type = type;
        this.reference = reference;
        this.reversalOfTransactionId = reversalOfTransactionId;
        this.postedAt = postedAt;
        this.entries = List.copyOf(entries);
    }

    public static LedgerTransaction of(
            UUID id, LedgerTransactionType type, String reference, Instant postedAt, List<LedgerEntry> entries) {
        return build(id, type, reference, null, postedAt, entries);
    }

    /**
     * Rebuilds a transaction as read back from storage, including its
     * {@code reversalOfTransactionId} if it has one — {@link #of} always
     * passes {@code null} there since only {@link #reverse} produces a
     * transaction with that field set. Still re-validates the balance
     * invariant against the persisted entries, so a corrupted row is
     * caught here rather than silently trusted.
     */
    public static LedgerTransaction reconstitute(
            UUID id,
            LedgerTransactionType type,
            String reference,
            UUID reversalOfTransactionId,
            Instant postedAt,
            List<LedgerEntry> entries) {
        return build(id, type, reference, reversalOfTransactionId, postedAt, entries);
    }

    private static LedgerTransaction build(
            UUID id,
            LedgerTransactionType type,
            String reference,
            UUID reversalOfTransactionId,
            Instant postedAt,
            List<LedgerEntry> entries) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(postedAt, "postedAt");
        Objects.requireNonNull(entries, "entries");
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("A ledger transaction must have at least one entry");
        }
        for (LedgerEntry entry : entries) {
            if (!entry.ledgerTransactionId().equals(id)) {
                throw new IllegalArgumentException(
                        "Entry %s references transaction %s, not %s".formatted(entry.id(), entry.ledgerTransactionId(), id));
            }
        }
        Map<Currency, List<LedgerEntry>> byCurrency =
                entries.stream().collect(Collectors.groupingBy(e -> e.amount().currency()));
        for (Map.Entry<Currency, List<LedgerEntry>> group : byCurrency.entrySet()) {
            Currency currency = group.getKey();
            Money sum = Money.zero(currency);
            for (LedgerEntry entry : group.getValue()) {
                sum = sum.add(entry.amount());
            }
            if (!sum.isZero()) {
                throw new UnbalancedLedgerTransactionException(currency, sum);
            }
        }
        return new LedgerTransaction(id, type, reference, reversalOfTransactionId, postedAt, entries);
    }

    /**
     * Builds the balanced reversal of this transaction: every entry with its
     * sign flipped, posted as a new immutable transaction rather than
     * mutating or deleting the original. Because negating every entry of an
     * already-balanced transaction is itself balanced by construction, this
     * can never fail validation.
     */
    public LedgerTransaction reverse(UUID reversalId, Instant postedAt, List<UUID> reversalEntryIds) {
        if (type == LedgerTransactionType.REVERSAL) {
            throw new IllegalStateException("Cannot reverse a reversal transaction %s".formatted(id));
        }
        if (reversalEntryIds.size() != entries.size()) {
            throw new IllegalArgumentException(
                    "Need exactly %d entry ids to reverse transaction %s, got %d"
                            .formatted(entries.size(), id, reversalEntryIds.size()));
        }
        List<LedgerEntry> reversedEntries = new java.util.ArrayList<>(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            LedgerEntry original = entries.get(i);
            reversedEntries.add(new LedgerEntry(
                    reversalEntryIds.get(i), reversalId, original.accountId(), original.amount().negate(), postedAt));
        }
        return build(reversalId, LedgerTransactionType.REVERSAL, "reversal-of:" + id, id, postedAt, reversedEntries);
    }

    public UUID id() {
        return id;
    }

    public LedgerTransactionType type() {
        return type;
    }

    public String reference() {
        return reference;
    }

    public UUID reversalOfTransactionId() {
        return reversalOfTransactionId;
    }

    public Instant postedAt() {
        return postedAt;
    }

    public List<LedgerEntry> entries() {
        return entries;
    }
}
