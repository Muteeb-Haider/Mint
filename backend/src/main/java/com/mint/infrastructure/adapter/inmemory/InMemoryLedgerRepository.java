package com.mint.infrastructure.adapter.inmemory;

import com.mint.application.port.LedgerRepository;
import com.mint.domain.ledger.Ledger;
import com.mint.domain.ledger.LedgerEntry;
import com.mint.domain.ledger.LedgerTransaction;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.util.List;
import java.util.UUID;

/** In-memory {@link LedgerRepository}, backed directly by the domain {@link Ledger}. */
public final class InMemoryLedgerRepository implements LedgerRepository {

    private final Ledger ledger = new Ledger();

    @Override
    public void append(LedgerTransaction transaction) {
        ledger.record(transaction);
    }

    @Override
    public Money recomputeBalance(UUID accountId, Currency currency) {
        return ledger.balanceOf(accountId, currency);
    }

    @Override
    public List<LedgerEntry> findEntriesByAccount(UUID accountId) {
        return ledger.entriesFor(accountId);
    }

    @Override
    public List<LedgerTransaction> findAll() {
        return ledger.transactions();
    }

    @Override
    public long countEntries() {
        return ledger.transactions().stream().mapToLong(t -> t.entries().size()).sum();
    }
}
