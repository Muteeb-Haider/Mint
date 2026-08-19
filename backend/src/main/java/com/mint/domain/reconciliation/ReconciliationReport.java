package com.mint.domain.reconciliation;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The output of one reconciliation run (see {@code
 * application.service.ReconciliationService}). Every count here is
 * measured against the actual account/ledger/transfer state at run time —
 * nothing in this type is a placeholder or an estimate.
 */
public record ReconciliationReport(
        UUID id,
        Instant runAt,
        int accountsChecked,
        int transfersChecked,
        int ledgerTransactionsChecked,
        int balanceMismatches,
        int unbalancedLedgerTransactions,
        int orphanLedgerTransactions,
        List<String> findings) {

    public ReconciliationReport {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(runAt, "runAt");
        findings = List.copyOf(findings);
    }

    public boolean isClean() {
        return balanceMismatches == 0 && unbalancedLedgerTransactions == 0 && orphanLedgerTransactions == 0;
    }
}
