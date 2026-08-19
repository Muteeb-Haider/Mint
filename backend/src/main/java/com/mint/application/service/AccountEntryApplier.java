package com.mint.application.service;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.OptimisticLockConflictException;
import com.mint.domain.account.Account;
import com.mint.domain.money.Money;

import java.util.UUID;

/**
 * Applies one signed ledger amount to an account, retrying on {@link
 * OptimisticLockConflictException} by re-reading the current row and
 * recomputing the change against it. Shared by every caller that mutates
 * account balances ({@link LedgerPoster}, {@link AccountFundingService}) so
 * the retry policy exists in exactly one place.
 */
final class AccountEntryApplier {

    static final int MAX_RETRIES = 5;

    private AccountEntryApplier() {}

    static Account applyWithRetry(AccountRepository repository, UUID accountId, Money signedAmount) {
        OptimisticLockConflictException lastConflict = null;
        for (int attempt = 0; attempt < MAX_RETRIES; attempt++) {
            Account account = repository.findById(accountId).orElseThrow(() -> new AccountNotFoundException(accountId));
            Account updated = account.applyEntry(signedAmount);
            try {
                return repository.save(updated);
            } catch (OptimisticLockConflictException conflict) {
                lastConflict = conflict;
            }
        }
        throw lastConflict;
    }
}
