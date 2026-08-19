package com.mint.application.port;

import java.util.UUID;

/**
 * Thrown by {@link AccountRepository#save} when the account row's version
 * no longer matches the version the caller read — another writer updated
 * it first. Callers are expected to re-read the account and retry (see
 * {@code application.service.CreateTransferService#applyEntryWithRetry}),
 * not to treat this as a permanent failure.
 */
public final class OptimisticLockConflictException extends RuntimeException {

    public OptimisticLockConflictException(UUID accountId, long expectedVersion) {
        super("Account %s was not at expected version %d — concurrent update lost the race".formatted(accountId, expectedVersion));
    }
}
