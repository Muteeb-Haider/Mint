package com.mint.domain.ledger;

/** What kind of business event a {@link LedgerTransaction} records. */
public enum LedgerTransactionType {
    TRANSFER,
    REVERSAL,
    ADJUSTMENT
}
