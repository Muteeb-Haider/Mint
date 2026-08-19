package com.mint.application.port;

import com.mint.domain.ledger.LedgerEntry;
import com.mint.domain.ledger.LedgerTransaction;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.util.List;
import java.util.UUID;

/** Port for the append-only ledger. There is deliberately no update or delete method. */
public interface LedgerRepository {

    void append(LedgerTransaction transaction);

    /** The true balance of an account, recomputed by summing its entries — used by reconciliation. */
    Money recomputeBalance(UUID accountId, Currency currency);

    /** An account's raw transaction history. */
    List<LedgerEntry> findEntriesByAccount(UUID accountId);

    List<LedgerTransaction> findAll();

    long countEntries();
}
