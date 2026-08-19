package com.mint.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdempotencyRecordJpaRepository extends JpaRepository<IdempotencyRecordEntity, String> {

    /**
     * The atomic primitive {@code JpaIdempotencyStoreAdapter#claim} is built
     * on: a native upsert that only inserts a fresh row when none exists
     * yet, relying on the {@code key} primary key's uniqueness. Affects one
     * row if this call's insert won, zero if a row was already there.
     */
    @Modifying(clearAutomatically = true)
    @Query(
            value = "insert into idempotency_records (key, request_fingerprint, status, result_reference, created_at, expires_at) "
                    + "values (:key, :fingerprint, 'IN_PROGRESS', null, :now, :expiresAt) "
                    + "on conflict (key) do nothing",
            nativeQuery = true)
    int insertIfAbsent(
            @Param("key") String key,
            @Param("fingerprint") String fingerprint,
            @Param("now") java.time.Instant now,
            @Param("expiresAt") java.time.Instant expiresAt);

    /**
     * Atomically reclaims a key whose prior attempt failed or whose TTL has
     * passed, in one conditional {@code UPDATE} — the same "reclaimable"
     * rule {@code InMemoryIdempotencyStore#claim} implements via {@code
     * ConcurrentHashMap.compute}. Affects a row only the first caller to
     * reach it; a second concurrent reclaim attempt affects zero rows.
     */
    @Modifying(clearAutomatically = true)
    @Query("update IdempotencyRecordEntity r set r.status = 'IN_PROGRESS', r.requestFingerprint = :fingerprint, "
            + "r.resultReference = null, r.createdAt = :now, r.expiresAt = :expiresAt "
            + "where r.key = :key and (r.status = 'FAILED' or r.expiresAt < :now)")
    int reclaimIfExpiredOrFailed(
            @Param("key") String key,
            @Param("fingerprint") String fingerprint,
            @Param("now") java.time.Instant now,
            @Param("expiresAt") java.time.Instant expiresAt);
}
