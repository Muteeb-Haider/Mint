package com.mint.domain.ledger;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

/**
 * Thrown when an attempt is made to construct a {@link LedgerTransaction}
 * whose entries do not sum to zero within some currency. This is the
 * central defense of the "money is never created or destroyed" invariant:
 * it is structurally impossible to build an unbalanced transaction object
 * in the first place, so no downstream code path can persist one.
 */
public final class UnbalancedLedgerTransactionException extends RuntimeException {

    public UnbalancedLedgerTransactionException(Currency currency, Money imbalance) {
        super("Ledger transaction is unbalanced in %s: entries sum to %s instead of 0"
                .formatted(currency, imbalance.amount().toPlainString()));
    }
}
