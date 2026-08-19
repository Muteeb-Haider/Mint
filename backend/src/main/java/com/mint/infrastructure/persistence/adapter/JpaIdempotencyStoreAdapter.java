package com.mint.infrastructure.persistence.adapter;

import com.mint.application.port.IdempotencyStore;
import com.mint.domain.idempotency.IdempotencyRecord;
import com.mint.domain.idempotency.IdempotencyStatus;
import com.mint.infrastructure.persistence.jpa.IdempotencyRecordEntity;
import com.mint.infrastructure.persistence.jpa.IdempotencyRecordJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Implements {@link IdempotencyStore} against Postgres. {@link #claim} is
 * two atomic SQL statements, tried in order — see {@code
 * IdempotencyRecordJpaRepository#insertIfAbsent} and {@code
 * #reclaimIfExpiredOrFailed} — rather than a single one, because "insert a
 * fresh key" and "reclaim an existing but stale key" are different SQL
 * shapes (INSERT vs. UPDATE). Each is independently atomic, and together
 * they cover every case {@code claim}'s contract requires; a caller can
 * only ever observe one of "I won" or "someone else already holds this
 * key", never a state in between.
 */
@Repository
public class JpaIdempotencyStoreAdapter implements IdempotencyStore {

    private final IdempotencyRecordJpaRepository jpaRepository;

    public JpaIdempotencyStoreAdapter(IdempotencyRecordJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public ClaimOutcome claim(String key, String requestFingerprint, Instant now, Duration ttl) {
        Instant expiresAt = now.plus(ttl);

        int inserted = jpaRepository.insertIfAbsent(key, requestFingerprint, now, expiresAt);
        if (inserted > 0) {
            return new ClaimOutcome(toDomain(jpaRepository.findById(key).orElseThrow()), true);
        }

        int reclaimed = jpaRepository.reclaimIfExpiredOrFailed(key, requestFingerprint, now, expiresAt);
        if (reclaimed > 0) {
            return new ClaimOutcome(toDomain(jpaRepository.findById(key).orElseThrow()), true);
        }

        return new ClaimOutcome(toDomain(jpaRepository.findById(key).orElseThrow()), false);
    }

    @Override
    @Transactional
    public void complete(String key, String resultReference, Instant now) {
        IdempotencyRecordEntity entity = jpaRepository.findById(key).orElseThrow();
        entity.setStatus(IdempotencyStatus.COMPLETED.name());
        entity.setResultReference(resultReference);
        jpaRepository.save(entity);
    }

    @Override
    @Transactional
    public void fail(String key, Instant now) {
        IdempotencyRecordEntity entity = jpaRepository.findById(key).orElseThrow();
        entity.setStatus(IdempotencyStatus.FAILED.name());
        jpaRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IdempotencyRecord> find(String key) {
        return jpaRepository.findById(key).map(this::toDomain);
    }

    private IdempotencyRecord toDomain(IdempotencyRecordEntity entity) {
        return new IdempotencyRecord(
                entity.getKey(),
                entity.getRequestFingerprint(),
                IdempotencyStatus.valueOf(entity.getStatus()),
                entity.getResultReference(),
                entity.getCreatedAt(),
                entity.getExpiresAt());
    }
}
