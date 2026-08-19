package com.mint.application.service;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.LedgerRepository;
import com.mint.domain.account.Account;
import com.mint.domain.ledger.LedgerEntry;
import com.mint.domain.ledger.LedgerTransaction;
import com.mint.domain.ledger.LedgerTransactionType;
import com.mint.domain.money.Money;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Funds a customer account from the {@code SYSTEM_SEED} account for that
 * currency — the only way a balance enters MINT from "outside" (standing in
 * for a deposit or card top-up MINT doesn't otherwise model). Posts a
 * balanced ledger transaction like any other money movement, so funding
 * never breaks the money-conservation invariant: it just makes the seed
 * account's negative balance the visible counterweight.
 */
public final class AccountFundingService {

    private final AccountRepository accountRepository;
    private final LedgerRepository ledgerRepository;
    private final Clock clock;

    public AccountFundingService(AccountRepository accountRepository, LedgerRepository ledgerRepository, Clock clock) {
        this.accountRepository = accountRepository;
        this.ledgerRepository = ledgerRepository;
        this.clock = clock;
    }

    public Account fund(UUID accountId, Money amount) {
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("Funding amount must be positive");
        }
        Account target = accountRepository.findById(accountId).orElseThrow(() -> new AccountNotFoundException(accountId));
        if (target.currency() != amount.currency()) {
            throw new IllegalArgumentException(
                    "Cannot fund a %s account with %s".formatted(target.currency(), amount.currency()));
        }

        UUID seedAccountId = SystemAccountIds.seed(amount.currency());
        Instant now = clock.instant();
        UUID txId = UUID.randomUUID();
        LedgerTransaction tx = LedgerTransaction.of(
                txId,
                LedgerTransactionType.ADJUSTMENT,
                "fund:" + accountId,
                now,
                List.of(
                        new LedgerEntry(UUID.randomUUID(), txId, seedAccountId, amount.negate(), now),
                        new LedgerEntry(UUID.randomUUID(), txId, accountId, amount, now)));

        AccountEntryApplier.applyWithRetry(accountRepository, seedAccountId, amount.negate());
        Account funded = AccountEntryApplier.applyWithRetry(accountRepository, accountId, amount);
        ledgerRepository.append(tx);
        return funded;
    }
}
