package com.mint.application.port;

import com.mint.domain.account.Account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port for account persistence. {@link #save} must perform an
 * optimistic-locked update — succeed only if the stored row's version still
 * matches {@code account.version()} before the change being saved was
 * computed, otherwise throw {@link OptimisticLockConflictException} — see
 * {@code DECISIONS.md#optimistic-locking} for why this project uses
 * optimistic rather than pessimistic locking for account balances.
 */
public interface AccountRepository {

    Optional<Account> findById(UUID id);

    /**
     * Persists {@code account}, which must be the result of calling {@link
     * Account#applyEntry} (or another mutator) on a snapshot this
     * repository previously returned. Implementations compare-and-swap on
     * version: the write only succeeds if no other save has happened to
     * this account since that snapshot was read.
     */
    Account save(Account account);

    Account insert(Account account);

    List<Account> findAll();
}
