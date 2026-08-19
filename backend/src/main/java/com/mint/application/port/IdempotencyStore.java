package com.mint.application.port;

import com.mint.domain.idempotency.IdempotencyRecord;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Port for atomically claiming an idempotency key before an operation runs.
 *
 * <p>The entire point of this interface is {@link #claim}: it must be a
 * single atomic operation. A "check if it exists, then insert if not" built
 * from two separate calls would reopen exactly the race idempotency exists
 * to close — two concurrent requests with the same key could both observe
 * "not present" and both proceed to execute the operation. Implementations
 * enforce atomicity with a database unique constraint (Postgres adapter,
 * via {@code INSERT ... ON CONFLICT DO NOTHING} then re-read) or an atomic
 * in-memory map operation ({@code ConcurrentHashMap.putIfAbsent}, in-memory
 * adapter).
 */
public interface IdempotencyStore {

    /**
     * Attempts to atomically claim {@code key}. If no record exists yet (or
     * the existing one has expired), creates a new {@code IN_PROGRESS}
     * record and returns it with {@code wonRace = true} — the caller is now
     * responsible for the operation and must eventually call {@link
     * #complete} or {@link #fail}. Otherwise returns the existing record
     * with {@code wonRace = false} and no state change.
     */
    ClaimOutcome claim(String key, String requestFingerprint, Instant now, Duration ttl);

    void complete(String key, String resultReference, Instant now);

    void fail(String key, Instant now);

    Optional<IdempotencyRecord> find(String key);

    record ClaimOutcome(IdempotencyRecord record, boolean wonRace) {}
}
