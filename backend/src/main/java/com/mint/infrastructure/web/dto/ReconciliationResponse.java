package com.mint.infrastructure.web.dto;

import com.mint.domain.reconciliation.ReconciliationReport;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReconciliationResponse(
        UUID id,
        Instant runAt,
        int accountsChecked,
        int transfersChecked,
        int ledgerTransactionsChecked,
        int balanceMismatches,
        int unbalancedLedgerTransactions,
        int orphanLedgerTransactions,
        boolean clean,
        List<String> findings) {

    public static ReconciliationResponse from(ReconciliationReport report) {
        return new ReconciliationResponse(
                report.id(),
                report.runAt(),
                report.accountsChecked(),
                report.transfersChecked(),
                report.ledgerTransactionsChecked(),
                report.balanceMismatches(),
                report.unbalancedLedgerTransactions(),
                report.orphanLedgerTransactions(),
                report.isClean(),
                report.findings());
    }
}
