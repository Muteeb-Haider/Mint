package com.mint.infrastructure.adapter.inmemory;

import com.mint.application.port.IdempotencyStore;
import com.mint.application.port.IdempotencyStore.ClaimOutcome;
import com.mint.domain.idempotency.IdempotencyStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the four idempotency scenarios called out in the project brief:
 * sequential duplicates, concurrent duplicates, retry after TTL timeout,
 * and retry after a partial (failed) attempt.
 */
class InMemoryIdempotencyStoreTest {

    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");
    private final Duration ttl = Duration.ofMinutes(5);

    @Test
    void sequentialDuplicateRequestDoesNotWinTheRaceOrCreateANewRecord() {
        IdempotencyStore store = new InMemoryIdempotencyStore();

        ClaimOutcome first = store.claim("key-1", "fingerprint-a", now, ttl);
        assertThat(first.wonRace()).isTrue();

        store.complete("key-1", "transfer-123", now.plusSeconds(1));

        ClaimOutcome duplicate = store.claim("key-1", "fingerprint-a", now.plusSeconds(2), ttl);
        assertThat(duplicate.wonRace()).isFalse();
        assertThat(duplicate.record().status()).isEqualTo(IdempotencyStatus.COMPLETED);
        assertThat(duplicate.record().resultReference()).isEqualTo("transfer-123");
    }

    @Test
    void concurrentDuplicateRequestsExactlyOneWinsTheRace() throws Exception {
        IdempotencyStore store = new InMemoryIdempotencyStore();
        int concurrency = 64;
        ExecutorService pool = Executors.newFixedThreadPool(concurrency);
        CountDownLatch ready = new CountDownLatch(concurrency);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger winners = new AtomicInteger();

        try {
            List<Callable<Void>> tasks = new java.util.ArrayList<>();
            for (int i = 0; i < concurrency; i++) {
                tasks.add(() -> {
                    ready.countDown();
                    go.await();
                    ClaimOutcome outcome = store.claim("shared-key", "fingerprint-a", now, ttl);
                    if (outcome.wonRace()) {
                        winners.incrementAndGet();
                    }
                    return null;
                });
            }
            // submit (non-blocking) rather than invokeAll (which would block the
            // caller until every task finishes — but every task is waiting on
            // `go`, which only this caller releases below, deadlocking).
            List<Future<Void>> futures = new java.util.ArrayList<>();
            for (Callable<Void> task : tasks) {
                futures.add(pool.submit(task));
            }
            ready.await();
            go.countDown();
            for (Future<Void> f : futures) {
                f.get();
            }
        } finally {
            pool.shutdown();
        }

        assertThat(winners.get())
                .as("exactly one of %d concurrent claims on the same key must win", concurrency)
                .isEqualTo(1);
    }

    @Test
    void retryAfterTtlExpiryIsTreatedAsAFreshAttempt() {
        IdempotencyStore store = new InMemoryIdempotencyStore();
        Duration shortTtl = Duration.ofSeconds(30);

        ClaimOutcome first = store.claim("key-2", "fingerprint-a", now, shortTtl);
        assertThat(first.wonRace()).isTrue();
        // Never completed or failed — simulates a request that crashed mid-flight.

        Instant afterExpiry = now.plus(shortTtl).plusSeconds(1);
        ClaimOutcome retry = store.claim("key-2", "fingerprint-a", afterExpiry, shortTtl);

        assertThat(retry.wonRace()).isTrue();
        assertThat(retry.record().status()).isEqualTo(IdempotencyStatus.IN_PROGRESS);
    }

    @Test
    void retryAfterPartialFailureIsAllowedImmediatelyWithoutWaitingForTtl() {
        IdempotencyStore store = new InMemoryIdempotencyStore();

        store.claim("key-3", "fingerprint-a", now, ttl);
        store.fail("key-3", now.plusSeconds(1));

        // Retried a moment later, well within the original TTL window.
        ClaimOutcome retry = store.claim("key-3", "fingerprint-a", now.plusSeconds(2), ttl);

        assertThat(retry.wonRace())
                .as("a failed attempt must be immediately reclaimable, not blocked until TTL expiry")
                .isTrue();
    }

    @Test
    void inProgressAndNotYetExpiredIsNotReclaimable() {
        IdempotencyStore store = new InMemoryIdempotencyStore();

        store.claim("key-4", "fingerprint-a", now, ttl);
        ClaimOutcome concurrentAttempt = store.claim("key-4", "fingerprint-a", now.plusSeconds(1), ttl);

        assertThat(concurrentAttempt.wonRace()).isFalse();
        assertThat(concurrentAttempt.record().status()).isEqualTo(IdempotencyStatus.IN_PROGRESS);
    }
}
