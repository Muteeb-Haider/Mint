package com.mint.domain.idempotency;

/**
 * Thrown when a request reuses an {@code Idempotency-Key} that was
 * previously used for a request with different content. Reusing a key for a
 * genuinely different request is a client bug — silently honoring it would
 * mean returning (or worse, executing) the wrong operation.
 */
public final class IdempotencyKeyConflictException extends RuntimeException {

    public IdempotencyKeyConflictException(String key) {
        super("Idempotency-Key '%s' was already used with a different request body".formatted(key));
    }
}
