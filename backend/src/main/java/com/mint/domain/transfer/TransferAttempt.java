package com.mint.domain.transfer;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One execution attempt at moving a {@link Transfer} through {@code
 * PROCESSING}. Most transfers have exactly one attempt; a transfer that
 * fails on a transient error (see the chaos-simulation scenarios in
 * {@code docs/}) and is retried produces a second attempt, preserving the
 * first as an audit record rather than overwriting it.
 */
public record TransferAttempt(
        UUID id, UUID transferId, int attemptNumber, TransferStatus resultingStatus, String failureReason, Instant startedAt, Instant finishedAt) {

    public TransferAttempt {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(transferId, "transferId");
        Objects.requireNonNull(resultingStatus, "resultingStatus");
        Objects.requireNonNull(startedAt, "startedAt");
        if (attemptNumber < 1) {
            throw new IllegalArgumentException("attemptNumber must be >= 1");
        }
    }

    public Optional<String> failureReasonOptional() {
        return Optional.ofNullable(failureReason);
    }
}
