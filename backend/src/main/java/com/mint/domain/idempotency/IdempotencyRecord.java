package com.mint.domain.idempotency;

import java.time.Instant;
import java.util.Objects;

/**
 * Tracks one client-supplied {@code Idempotency-Key} through its lifecycle.
 *
 * <p>{@code requestFingerprint} is a hash of the semantically-relevant
 * request fields (from-account, to-account, amount, currency — see
 * {@code application.service.RequestFingerprint}). Reusing a key with a
 * <em>different</em> fingerprint is rejected as a client error rather than
 * silently returning the old result or double-processing — see {@code
 * IdempotencyKeyConflictException}.
 */
public record IdempotencyRecord(
        String key,
        String requestFingerprint,
        IdempotencyStatus status,
        String resultReference,
        Instant createdAt,
        Instant expiresAt) {

    public IdempotencyRecord {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(requestFingerprint, "requestFingerprint");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(expiresAt, "expiresAt");
        if (status == IdempotencyStatus.COMPLETED && resultReference == null) {
            throw new IllegalArgumentException("A COMPLETED idempotency record must have a resultReference");
        }
    }

    public static IdempotencyRecord begin(String key, String requestFingerprint, Instant now, Instant expiresAt) {
        return new IdempotencyRecord(key, requestFingerprint, IdempotencyStatus.IN_PROGRESS, null, now, expiresAt);
    }

    public IdempotencyRecord complete(String resultReference) {
        return new IdempotencyRecord(key, requestFingerprint, IdempotencyStatus.COMPLETED, resultReference, createdAt, expiresAt);
    }

    public IdempotencyRecord fail() {
        return new IdempotencyRecord(key, requestFingerprint, IdempotencyStatus.FAILED, null, createdAt, expiresAt);
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }

    public boolean matchesFingerprint(String otherFingerprint) {
        return requestFingerprint.equals(otherFingerprint);
    }
}
