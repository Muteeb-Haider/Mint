package com.mint.domain.idempotency;

public enum IdempotencyStatus {
    /** The original request is still being processed; a duplicate should wait or be told to retry. */
    IN_PROGRESS,
    /** The original request finished successfully; {@code resultReference} points at its result. */
    COMPLETED,
    /** The original request failed; a duplicate is free to be retried as a fresh attempt. */
    FAILED
}
