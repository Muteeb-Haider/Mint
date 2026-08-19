package com.mint.application.service;

import com.mint.domain.account.Account;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.domain.reconciliation.ReconciliationReport;
import com.mint.domain.transfer.Transfer;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ReconciliationServiceTest {

    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void afterSeveralRealTransfersTheLedgerAndBalancesAgreeExactly() {
        TransferFixture fx = new TransferFixture(now);
        ReconciliationService reconciliationService =
                new ReconciliationService(fx.accountRepository, fx.ledgerRepository, fx.transferRepository, fx.clock);

        Account a = fx.openAndFundCustomer(Currency.EUR, "1000.00");
        Account b = fx.openCustomer(Currency.EUR);
        Account c = fx.openCustomer(Currency.EUR);

        fx.createTransferService.execute(new CreateTransferCommand("r-1", a.id(), b.id(), Money.of("100.00", Currency.EUR), null));
        fx.createTransferService.execute(new CreateTransferCommand("r-2", b.id(), c.id(), Money.of("40.00", Currency.EUR), null));
        fx.createTransferService.execute(new CreateTransferCommand("r-3", a.id(), c.id(), Money.of("10.00", Currency.EUR), null));

        ReconciliationReport report = reconciliationService.run();

        assertThat(report.isClean()).as("findings: %s", report.findings()).isTrue();
        assertThat(report.balanceMismatches()).isZero();
        assertThat(report.unbalancedLedgerTransactions()).isZero();
        assertThat(report.orphanLedgerTransactions()).isZero();
        assertThat(report.accountsChecked()).isGreaterThanOrEqualTo(3); // + system accounts
        assertThat(report.transfersChecked()).isEqualTo(3);
    }

    @Test
    void detectsAMaterializedBalanceThatHasDriftedFromTheLedger() {
        TransferFixture fx = new TransferFixture(now);
        ReconciliationService reconciliationService =
                new ReconciliationService(fx.accountRepository, fx.ledgerRepository, fx.transferRepository, fx.clock);

        Account account = fx.openAndFundCustomer(Currency.EUR, "500.00");
        // Corrupt the materialized balance directly, bypassing the ledger — simulates the class of bug
        // reconciliation exists to catch (e.g. a partial write that updated the account row but not the ledger).
        Account corrupted = fx.accountRepository.findById(account.id()).orElseThrow();
        fx.accountRepository.save(com.mint.domain.account.Account.reconstitute(
                corrupted.id(),
                corrupted.ownerId(),
                corrupted.type(),
                corrupted.currency(),
                corrupted.status(),
                Money.of("999.00", Currency.EUR),
                corrupted.version() + 1,
                corrupted.createdAt()));

        ReconciliationReport report = reconciliationService.run();

        assertThat(report.isClean()).isFalse();
        assertThat(report.balanceMismatches()).isEqualTo(1);
        assertThat(report.findings()).anyMatch(f -> f.contains(account.id().toString()));
    }
}
