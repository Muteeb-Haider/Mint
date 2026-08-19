package com.mint.infrastructure.persistence;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.FxQuoteRepository;
import com.mint.application.service.AccountFundingService;
import com.mint.application.service.CreateTransferCommand;
import com.mint.application.service.CreateTransferService;
import com.mint.application.service.ReconciliationService;
import com.mint.application.service.SystemAccounts;
import com.mint.domain.account.Account;
import com.mint.domain.account.AccountType;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.domain.reconciliation.ReconciliationReport;
import com.mint.domain.transfer.Transfer;
import com.mint.domain.transfer.TransferStatus;
import com.mint.MintApplication;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end proof that the JPA adapters and Flyway schema actually work
 * against real Postgres, not just against the in-memory stand-ins the fast
 * suite uses. Requires a Docker daemon (Testcontainers starts a real
 * Postgres container) — run via {@code ./gradlew integrationTest}. This
 * class is intentionally not part of the default {@code test} task; see
 * {@code build.gradle}'s task definitions and comments there.
 */
@Tag("integration")
@Testcontainers
@SpringBootTest(classes = MintApplication.class)
class JpaPersistenceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("mint")
            .withUsername("mint")
            .withPassword("mint");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AccountFundingService accountFundingService;

    @Autowired
    private CreateTransferService createTransferService;

    @Autowired
    private ReconciliationService reconciliationService;

    @Autowired
    private FxQuoteRepository fxQuoteRepository;

    @Autowired
    private Clock clock;

    @Test
    void sameCurrencyTransferPersistsAndCompletesAgainstRealPostgres() {
        SystemAccounts.ensureProvisioned(accountRepository, clock.instant());

        Account sender = accountRepository.insert(
                Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, clock.instant()));
        Account receiver = accountRepository.insert(
                Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, clock.instant()));
        accountFundingService.fund(sender.id(), Money.of("500.00", Currency.EUR));

        Transfer transfer = createTransferService.execute(
                new CreateTransferCommand("pg-key-1", sender.id(), receiver.id(), Money.of("100.00", Currency.EUR), null));

        assertThat(transfer.status()).isEqualTo(TransferStatus.COMPLETED);
        assertThat(accountRepository.findById(receiver.id()).orElseThrow().balance()).isEqualTo(Money.of("100.00", Currency.EUR));

        ReconciliationReport report = reconciliationService.run();
        assertThat(report.isClean()).as("findings: %s", report.findings()).isTrue();
    }

    @Test
    void concurrentTransfersAgainstRealPostgresNeverOverdrawOrLoseAnUpdate() throws Exception {
        SystemAccounts.ensureProvisioned(accountRepository, clock.instant());
        Account sender = accountRepository.insert(
                Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, clock.instant()));
        Account receiverA = accountRepository.insert(
                Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, clock.instant()));
        Account receiverB = accountRepository.insert(
                Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, clock.instant()));
        accountFundingService.fund(sender.id(), Money.of("100.00", Currency.EUR));

        CreateTransferCommand commandA =
                new CreateTransferCommand("pg-concurrent-a", sender.id(), receiverA.id(), Money.of("60.00", Currency.EUR), null);
        CreateTransferCommand commandB =
                new CreateTransferCommand("pg-concurrent-b", sender.id(), receiverB.id(), Money.of("60.00", Currency.EUR), null);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Callable<Transfer> taskA = () -> {
                ready.countDown();
                go.await();
                return createTransferService.execute(commandA);
            };
            Callable<Transfer> taskB = () -> {
                ready.countDown();
                go.await();
                return createTransferService.execute(commandB);
            };
            Future<Transfer> futureA = pool.submit(taskA);
            Future<Transfer> futureB = pool.submit(taskB);
            ready.await();
            go.countDown();

            Transfer resultA = futureA.get();
            Transfer resultB = futureB.get();

            long completedCount = java.util.stream.Stream.of(resultA, resultB)
                    .filter(t -> t.status() == TransferStatus.COMPLETED)
                    .count();
            assertThat(completedCount).isEqualTo(1);

            Money finalBalance = accountRepository.findById(sender.id()).orElseThrow().balance();
            assertThat(finalBalance.isNegative()).isFalse();

            ReconciliationReport report = reconciliationService.run();
            assertThat(report.isClean()).as("findings: %s", report.findings()).isTrue();
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void reusingAnFxQuoteAcrossTwoTransfersOnlyEverSucceedsOnce() {
        SystemAccounts.ensureProvisioned(accountRepository, clock.instant());
        var fxRateProvider = new com.mint.domain.fx.DeterministicFxRateProvider();
        Account sender = accountRepository.insert(
                Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, clock.instant()));
        Account receiverA = accountRepository.insert(
                Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.USD, clock.instant()));
        Account receiverB = accountRepository.insert(
                Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.USD, clock.instant()));
        accountFundingService.fund(sender.id(), Money.of("500.00", Currency.EUR));

        var rate = fxRateProvider.rateFor(Currency.EUR, Currency.USD, clock.instant());
        var quote = com.mint.domain.fx.FXQuote.create(
                UUID.randomUUID(), rate, Money.of("50.00", Currency.EUR), Duration.ofSeconds(30), clock.instant());
        fxQuoteRepository.save(quote);

        Transfer first = createTransferService.execute(new CreateTransferCommand(
                "pg-quote-a", sender.id(), receiverA.id(), Money.of("50.00", Currency.EUR), quote.id()));
        assertThat(first.status()).isEqualTo(TransferStatus.COMPLETED);

        Transfer second = createTransferService.execute(new CreateTransferCommand(
                "pg-quote-b", sender.id(), receiverB.id(), Money.of("50.00", Currency.EUR), quote.id()));
        assertThat(second.status()).isEqualTo(TransferStatus.FAILED);
        assertThat(second.failureReason().orElseThrow()).contains("already used");
    }
}
