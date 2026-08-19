package com.mint.application.service;

/**
 * A concurrent request with the same {@code Idempotency-Key} is still being
 * processed. This is the losing side of a concurrent-duplicate race — the
 * caller should retry shortly rather than the system executing the
 * operation twice.
 */
public final class TransferInProgressException extends RuntimeException {
    public TransferInProgressException(String idempotencyKey) {
        super("A transfer with Idempotency-Key '%s' is still in progress".formatted(idempotencyKey));
    }
}
