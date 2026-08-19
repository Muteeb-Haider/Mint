package com.mint.application.service;

import com.mint.domain.account.Account;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.domain.transfer.Transfer;
import com.mint.domain.transfer.TransferStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercises {@link CreateTransferService} under real thread concurrency
 * against the in-memory adapters — the fast, Docker-free stand-in for what
 * the Testcontainers-backed Postgres suite proves against a real database
 * (see {@code infrastructure} integration tests).
 */
class TransferConcurrencyTest {

    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void twoConcurrentTransfersThatWouldTogetherOverdrawLeaveExactlyOneCompleted() throws Exception {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "100.00");
        Account receiverA = fx.openCustomer(Currency.EUR);
        Account receiverB = fx.openCustomer(Currency.EUR);

        // Each transfer alone (60 + 1.00 fee = 61) fits in 100; both together (122) do not.
        CreateTransferCommand commandA =
                new CreateTransferCommand("concurrent-a", sender.id(), receiverA.id(), Money.of("60.00", Currency.EUR), null);
        CreateTransferCommand commandB =
                new CreateTransferCommand("concurrent-b", sender.id(), receiverB.id(), Money.of("60.00", Currency.EUR), null);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Callable<Transfer> taskA = () -> {
                ready.countDown();
                go.await();
                return fx.createTransferService.execute(commandA);
            };
            Callable<Transfer> taskB = () -> {
                ready.countDown();
                go.await();
                return fx.createTransferService.execute(commandB);
            };
            Future<Transfer> futureA = pool.submit(taskA);
            Future<Transfer> futureB = pool.submit(taskB);
            ready.await();
            go.countDown();

            Transfer resultA = futureA.get();
            Transfer resultB = futureB.get();

            List<Transfer> results = List.of(resultA, resultB);
            long completed = results.stream().filter(t -> t.status() == TransferStatus.COMPLETED).count();
            long failed = results.stream().filter(t -> t.status() == TransferStatus.FAILED).count();

            assertThat(completed).as("exactly one of the two overdrawing transfers must complete").isEqualTo(1);
            assertThat(failed).isEqualTo(1);

            Money finalBalance = fx.accountRepository.findById(sender.id()).orElseThrow().balance();
            assertThat(finalBalance.isNegative()).as("balance must never go negative").isFalse();
            assertThat(finalBalance).isEqualTo(Money.of("39.00", Currency.EUR)); // 100 - (60 + 1.00 fee)

            // Money conservation: whatever the sender lost, the ledger accounts for exactly.
            Money ledgerSenderBalance = fx.ledgerRepository.recomputeBalance(sender.id(), Currency.EUR);
            assertThat(ledgerSenderBalance).isEqualTo(finalBalance);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void manyConcurrentRequestsWithTheSameIdempotencyKeyDebitExactlyOnce() throws Exception {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "1000.00");
        Account receiver = fx.openCustomer(Currency.EUR);
        CreateTransferCommand command =
                new CreateTransferCommand("shared-idempotency-key", sender.id(), receiver.id(), Money.of("50.00", Currency.EUR), null);

        int concurrency = 32;
        ExecutorService pool = Executors.newFixedThreadPool(concurrency);
        CountDownLatch ready = new CountDownLatch(concurrency);
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Callable<Object>> tasks = new ArrayList<>();
            for (int i = 0; i < concurrency; i++) {
                tasks.add(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        return fx.createTransferService.execute(command);
                    } catch (RuntimeException e) {
                        return e;
                    }
                });
            }
            List<Future<Object>> futures = new ArrayList<>();
            for (Callable<Object> task : tasks) {
                futures.add(pool.submit(task));
            }
            ready.await();
            go.countDown();

            List<Object> outcomes = new ArrayList<>();
            for (Future<Object> f : futures) {
                outcomes.add(f.get());
            }

            List<Transfer> transfers = outcomes.stream()
                    .filter(o -> o instanceof Transfer)
                    .map(o -> (Transfer) o)
                    .toList();
            List<Object> exceptions = outcomes.stream().filter(o -> o instanceof RuntimeException).toList();

            // Every non-exceptional outcome must be the *same* transfer — no duplicate was ever created.
            assertThat(transfers).isNotEmpty();
            UUID theTransferId = transfers.get(0).id();
            assertThat(transfers).allSatisfy(t -> assertThat(t.id()).isEqualTo(theTransferId));

            // Any losers that raced an in-flight attempt must have failed with exactly this, never anything else.
            assertThat(exceptions).allSatisfy(e -> assertThat(e).isInstanceOf(TransferInProgressException.class));

            assertThat(fx.accountRepository.findById(sender.id()).orElseThrow().balance())
                    .as("the sender must be debited exactly once regardless of how many duplicate requests raced")
                    .isEqualTo(Money.of("949.00", Currency.EUR)); // 1000 - 50 - 1.00 fee
        } finally {
            pool.shutdown();
        }
    }
}
