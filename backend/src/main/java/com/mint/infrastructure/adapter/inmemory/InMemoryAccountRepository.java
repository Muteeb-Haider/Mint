package com.mint.infrastructure.adapter.inmemory;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.OptimisticLockConflictException;
import com.mint.domain.account.Account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory {@link AccountRepository}. {@link #save} implements the same
 * compare-and-swap contract the Postgres adapter provides with {@code
 * UPDATE ... WHERE version = ?}: {@link ConcurrentHashMap#compute} runs the
 * check-and-replace atomically per key, so two threads racing to save the
 * same account can never both "win" — exactly the property the concurrency
 * test suite exercises.
 */
public final class InMemoryAccountRepository implements AccountRepository {

    private final ConcurrentHashMap<UUID, Account> accounts = new ConcurrentHashMap<>();

    @Override
    public Optional<Account> findById(UUID id) {
        return Optional.ofNullable(accounts.get(id));
    }

    @Override
    public Account save(Account account) {
        return accounts.compute(account.id(), (id, existing) -> {
            if (existing == null) {
                throw new IllegalStateException("Account %s does not exist".formatted(id));
            }
            long expectedPriorVersion = account.version() - 1;
            if (existing.version() != expectedPriorVersion) {
                throw new OptimisticLockConflictException(id, expectedPriorVersion);
            }
            return account;
        });
    }

    @Override
    public Account insert(Account account) {
        Account previous = accounts.putIfAbsent(account.id(), account);
        if (previous != null) {
            throw new IllegalStateException("Account %s already exists".formatted(account.id()));
        }
        return account;
    }

    @Override
    public List<Account> findAll() {
        return List.copyOf(accounts.values());
    }
}
