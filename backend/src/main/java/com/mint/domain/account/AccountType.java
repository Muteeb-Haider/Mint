package com.mint.domain.account;

/**
 * What role an account plays. Customer accounts belong to a {@code User};
 * system accounts are internal bookkeeping accounts MINT posts to so that
 * every ledger transaction balances within each currency (see
 * {@code com.mint.domain.ledger.LedgerTransaction}):
 *
 * <ul>
 *   <li>{@code SYSTEM_FX_CLEARING} — the counterparty leg of a cross-currency
 *       transfer. Debited in the source currency, credited in the target
 *       currency, so it nets to a non-zero balance per currency that tracks
 *       MINT's open FX exposure (a real venue would hedge or square this;
 *       MINT's reconciliation report surfaces it instead — see
 *       {@code com.mint.domain.reconciliation}).</li>
 *   <li>{@code SYSTEM_FEE_REVENUE} — where collected transfer fees are
 *       credited.</li>
 *   <li>{@code SYSTEM_SEED} — the counterparty for funding a customer
 *       account from outside MINT (a deposit, a card top-up — sources MINT
 *       doesn't otherwise model). Debited when a customer account is
 *       funded, so that operation is still a balanced ledger transaction
 *       rather than balance being materialized out of nowhere.</li>
 * </ul>
 */
public enum AccountType {
    CUSTOMER,
    SYSTEM_FX_CLEARING,
    SYSTEM_FEE_REVENUE,
    SYSTEM_SEED;

    /** Whether this account is allowed to carry a negative balance. */
    public boolean allowsNegativeBalance() {
        return this != CUSTOMER;
    }
}
