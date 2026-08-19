package com.mint.infrastructure.adapter.inmemory;

import com.mint.application.port.IdempotencyStore;
import com.mint.domain.idempotency.IdempotencyRecord;
import com.mint.domain.idempotency.IdempotencyStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory {@link IdempotencyStore}, backed by {@link ConcurrentHashMap}.
 *
 * <p>Atomicity of {@link #claim} relies on {@link ConcurrentHashMap#compute}
 * being guaranteed atomic per key: the JDK executes the whole remapping
 * function while holding that bucket's lock, so two threads racing on the
 * same key can never both observe "absent" and both create a fresh record.
 * This is the same guarantee the Postgres adapter gets from a unique
 * constraint plus {@code INSERT ... ON CONFLICT DO NOTHING} — different
 * mechanism, same atomicity contract, which is exactly what the port
 * interface requires of any implementation.
 */
public final class InMemoryIdempotencyStore implements IdempotencyStore {

    private final ConcurrentHashMap<String, IdempotencyRecord> records = new ConcurrentHashMap<>();

    @Override
    public ClaimOutcome claim(String key, String requestFingerprint, Instant now, Duration ttl) {
        boolean[] wonRace = new boolean[1];
        IdempotencyRecord result = records.compute(key, (k, existing) -> {
            boolean reclaimable =
                    existing == null || existing.isExpired(now) || existing.status() == IdempotencyStatus.FAILED;
            if (reclaimable) {
                wonRace[0] = true;
                return IdempotencyRecord.begin(key, requestFingerprint, now, now.plus(ttl));
            }
            wonRace[0] = false;
            return existing;
        });
        return new ClaimOutcome(result, wonRace[0]);
    }

    @Override
    public void complete(String key, String resultReference, Instant now) {
        records.computeIfPresent(key, (k, existing) -> existing.complete(resultReference));
    }

    @Override
    public void fail(String key, Instant now) {
        records.computeIfPresent(key, (k, existing) -> existing.fail());
    }

    @Override
    public Optional<IdempotencyRecord> find(String key) {
        return Optional.ofNullable(records.get(key));
    }
}
