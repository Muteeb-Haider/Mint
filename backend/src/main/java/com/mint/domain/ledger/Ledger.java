package com.mint.domain.ledger;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * An append-only collection of {@link LedgerTransaction}s and the
 * operations MINT needs over them: deriving an account's balance from its
 * entries, and checking the system-wide "money is conserved" invariant.
 *
 * <p>This class is the in-memory reference implementation used by domain
 * and application-layer tests (via {@code InMemoryLedgerRepository}) and by
 * the invariant test suite. The production system additionally persists
 * every entry to Postgres inside the same database transaction as the
 * account balance update (see {@code ARCHITECTURE.md#ledger-and-balances});
 * the invariants proven here against this in-memory model are the same
 * invariants the SQL schema and repository adapter are designed to
 * preserve.
 *
 * <p>Thread-safety: a single {@link java.util.concurrent.locks.ReentrantReadWriteLock}
 * guards the transaction list so concurrent {@link #record} calls (as
 * exercised by the concurrency test suite) never interleave a torn read of
 * {@link #balanceOf}.
 */
public final class Ledger {

    private final List<LedgerTransaction> transactions = new ArrayList<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public void record(LedgerTransaction transaction) {
        Objects.requireNonNull(transaction, "transaction");
        lock.writeLock().lock();
        try {
            transactions.add(transaction);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** The balance of one account in one currency, derived purely from posted entries. */
    public Money balanceOf(UUID accountId, Currency currency) {
        lock.readLock().lock();
        try {
            Money total = Money.zero(currency);
            for (LedgerTransaction transaction : transactions) {
                for (LedgerEntry entry : transaction.entries()) {
                    if (entry.accountId().equals(accountId) && entry.amount().currency() == currency) {
                        total = total.add(entry.amount());
                    }
                }
            }
            return total;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Sum of every posted entry across every account, in one currency. Every
     * individual {@link LedgerTransaction} is balanced by construction, so
     * this must always be zero — it is the money-conservation invariant
     * restated at the whole-ledger level, and the invariant test suite
     * checks it holds after thousands of synthetic transfers.
     */
    public Money totalAcrossAllAccounts(Currency currency) {
        lock.readLock().lock();
        try {
            Money total = Money.zero(currency);
            for (LedgerTransaction transaction : transactions) {
                for (LedgerEntry entry : transaction.entries()) {
                    if (entry.amount().currency() == currency) {
                        total = total.add(entry.amount());
                    }
                }
            }
            return total;
        } finally {
            lock.readLock().unlock();
        }
    }

    /** Every entry posted against one account, in the order they were recorded — an account's raw transaction history. */
    public List<LedgerEntry> entriesFor(UUID accountId) {
        lock.readLock().lock();
        try {
            List<LedgerEntry> result = new ArrayList<>();
            for (LedgerTransaction transaction : transactions) {
                for (LedgerEntry entry : transaction.entries()) {
                    if (entry.accountId().equals(accountId)) {
                        result.add(entry);
                    }
                }
            }
            return result;
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<LedgerTransaction> transactions() {
        lock.readLock().lock();
        try {
            return List.copyOf(transactions);
        } finally {
            lock.readLock().unlock();
        }
    }

    public int transactionCount() {
        lock.readLock().lock();
        try {
            return transactions.size();
        } finally {
            lock.readLock().unlock();
        }
    }
}
