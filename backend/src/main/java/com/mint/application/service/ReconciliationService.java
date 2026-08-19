package com.mint.application.service;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.LedgerRepository;
import com.mint.application.port.TransferRepository;
import com.mint.domain.account.Account;
import com.mint.domain.ledger.LedgerEntry;
import com.mint.domain.ledger.LedgerTransaction;
import com.mint.domain.ledger.LedgerTransactionType;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.domain.reconciliation.ReconciliationReport;
import com.mint.domain.transfer.Transfer;

import java.time.Clock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Independently re-derives the facts the rest of the system relies on and
 * reports any drift, rather than trusting that every invariant enforced at
 * write time (balanced {@link LedgerTransaction}s, in-sync materialized
 * balances) actually held in practice. Three checks:
 *
 * <ol>
 *   <li><b>Balance mismatches</b> — for every account, does the
 *       materialized {@link Account#balance()} equal the balance
 *       independently recomputed by summing its ledger entries?</li>
 *   <li><b>Unbalanced ledger transactions</b> — re-verifies every posted
 *       {@link LedgerTransaction} sums to zero per currency, rather than
 *       trusting the constructor-time check that already enforced this
 *       (defense in depth: this is what would catch a bug in that check,
 *       or corruption introduced after the fact).</li>
 *   <li><b>Orphan ledger transactions</b> — a {@code TRANSFER}-type ledger
 *       transaction whose reference doesn't resolve to a real {@link
 *       Transfer} record would mean money moved without the aggregate that
 *       was supposed to have caused it.</li>
 * </ol>
 */
public final class ReconciliationService {

    private final AccountRepository accountRepository;
    private final LedgerRepository ledgerRepository;
    private final TransferRepository transferRepository;
    private final Clock clock;

    public ReconciliationService(
            AccountRepository accountRepository, LedgerRepository ledgerRepository, TransferRepository transferRepository, Clock clock) {
        this.accountRepository = accountRepository;
        this.ledgerRepository = ledgerRepository;
        this.transferRepository = transferRepository;
        this.clock = clock;
    }

    public ReconciliationReport run() {
        List<Account> accounts = accountRepository.findAll();
        List<Transfer> transfers = transferRepository.findAll();
        List<LedgerTransaction> ledgerTransactions = ledgerRepository.findAll();
        List<String> findings = new ArrayList<>();

        int balanceMismatches = 0;
        for (Account account : accounts) {
            Money recomputed = ledgerRepository.recomputeBalance(account.id(), account.currency());
            if (!recomputed.equals(account.balance())) {
                balanceMismatches++;
                findings.add("Account %s: materialized balance %s does not match ledger-derived balance %s"
                        .formatted(account.id(), account.balance(), recomputed));
            }
        }

        int unbalanced = 0;
        for (LedgerTransaction tx : ledgerTransactions) {
            Map<Currency, Money> sumsByCurrency = new EnumMap<>(Currency.class);
            for (LedgerEntry entry : tx.entries()) {
                sumsByCurrency.merge(entry.amount().currency(), entry.amount(), Money::add);
            }
            boolean balanced = sumsByCurrency.values().stream().allMatch(Money::isZero);
            if (!balanced) {
                unbalanced++;
                findings.add("Ledger transaction %s does not sum to zero on re-verification".formatted(tx.id()));
            }
        }

        int orphans = 0;
        for (LedgerTransaction tx : ledgerTransactions) {
            if (tx.type() != LedgerTransactionType.TRANSFER || !tx.reference().startsWith("transfer:")) {
                continue;
            }
            UUID transferId = UUID.fromString(tx.reference().substring("transfer:".length()));
            if (transferRepository.findById(transferId).isEmpty()) {
                orphans++;
                findings.add("Ledger transaction %s references unknown transfer %s".formatted(tx.id(), transferId));
            }
        }

        return new ReconciliationReport(
                UUID.randomUUID(),
                clock.instant(),
                accounts.size(),
                transfers.size(),
                ledgerTransactions.size(),
                balanceMismatches,
                unbalanced,
                orphans,
                findings);
    }
}
