package com.mint.application.service;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.AuditEventRepository;
import com.mint.application.port.LedgerRepository;
import com.mint.application.port.TransferRepository;
import com.mint.domain.account.Account;
import com.mint.domain.account.AccountNotActiveException;
import com.mint.domain.account.InsufficientFundsException;
import com.mint.domain.audit.AuditEvent;
import com.mint.domain.ledger.LedgerEntry;
import com.mint.domain.ledger.LedgerTransaction;
import com.mint.domain.ledger.LedgerTransactionType;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.domain.transfer.Transfer;
import com.mint.domain.transfer.TransferAttempt;
import com.mint.domain.transfer.TransferStatus;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Shared "post the balanced ledger transaction and move a transfer to its
 * final state" logic, used by both {@link CreateTransferService} (the
 * {@code ALLOW} path) and {@link TransferReviewService} (a reviewer
 * approving a {@code REQUIRES_REVIEW} transfer). Kept as its own class so
 * that behavior — and its tests — exist in exactly one place rather than
 * being duplicated across the two callers.
 */
final class LedgerPoster {

    private final AccountRepository accountRepository;
    private final LedgerRepository ledgerRepository;
    private final TransferRepository transferRepository;
    private final AuditEventRepository auditEventRepository;
    private final Clock clock;

    LedgerPoster(
            AccountRepository accountRepository,
            LedgerRepository ledgerRepository,
            TransferRepository transferRepository,
            AuditEventRepository auditEventRepository,
            Clock clock) {
        this.accountRepository = accountRepository;
        this.ledgerRepository = ledgerRepository;
        this.transferRepository = transferRepository;
        this.auditEventRepository = auditEventRepository;
        this.clock = clock;
    }

    Transfer processAndComplete(Transfer transfer, Account sender, Account receiver, Instant now) {
        transfer = advance(transfer, TransferStatus.PROCESSING, now);
        int attemptNumber = transferRepository.findAttempts(transfer.id()).size() + 1;
        Instant attemptStart = now;

        LedgerTransaction ledgerTx = buildLedgerTransaction(transfer, sender, receiver, now);
        try {
            for (LedgerEntry entry : ledgerTx.entries()) {
                applyEntryWithRetry(entry.accountId(), entry.amount());
            }
            ledgerRepository.append(ledgerTx);
        } catch (InsufficientFundsException | AccountNotActiveException e) {
            transferRepository.saveAttempt(new TransferAttempt(
                    UUID.randomUUID(), transfer.id(), attemptNumber, TransferStatus.FAILED, e.getMessage(), attemptStart, clock.instant()));
            return failTransfer(transfer, e.getMessage(), clock.instant());
        }

        transfer = transfer.withLedgerTransaction(ledgerTx.id());
        transfer = advance(transfer, TransferStatus.COMPLETED, clock.instant());
        transferRepository.saveAttempt(new TransferAttempt(
                UUID.randomUUID(), transfer.id(), attemptNumber, TransferStatus.COMPLETED, null, attemptStart, transfer.updatedAt()));
        audit(transfer.id(), "TransferCompleted", transfer.updatedAt(), "ledgerTransaction=" + ledgerTx.id());
        return transfer;
    }

    Transfer failTransfer(Transfer transfer, String reason, Instant now) {
        Transfer failed = transfer.fail(reason, now);
        failed = transferRepository.save(failed);
        audit(failed.id(), "TransferFailed", now, reason);
        return failed;
    }

    private LedgerTransaction buildLedgerTransaction(Transfer transfer, Account sender, Account receiver, Instant now) {
        UUID txId = UUID.randomUUID();
        List<LedgerEntry> entries = new ArrayList<>();
        Money totalDebit = transfer.totalDebit();

        entries.add(newEntry(txId, sender.id(), totalDebit.negate(), now));

        if (transfer.fxQuoteId().isPresent()) {
            UUID senderClearing = SystemAccountIds.fxClearing(sender.currency());
            UUID receiverClearing = SystemAccountIds.fxClearing(receiver.currency());
            entries.add(newEntry(txId, senderClearing, transfer.requestedAmount(), now));
            addFeeEntryIfNonZero(entries, txId, transfer, sender.currency(), now);
            entries.add(newEntry(txId, receiverClearing, transfer.receiveAmount().negate(), now));
            entries.add(newEntry(txId, receiver.id(), transfer.receiveAmount(), now));
        } else {
            entries.add(newEntry(txId, receiver.id(), transfer.requestedAmount(), now));
            addFeeEntryIfNonZero(entries, txId, transfer, sender.currency(), now);
        }

        return LedgerTransaction.of(txId, LedgerTransactionType.TRANSFER, "transfer:" + transfer.id(), now, entries);
    }

    private void addFeeEntryIfNonZero(List<LedgerEntry> entries, UUID txId, Transfer transfer, Currency currency, Instant now) {
        if (!transfer.feeAmount().isZero()) {
            entries.add(newEntry(txId, SystemAccountIds.feeRevenue(currency), transfer.feeAmount(), now));
        }
    }

    private LedgerEntry newEntry(UUID txId, UUID accountId, Money amount, Instant now) {
        return new LedgerEntry(UUID.randomUUID(), txId, accountId, amount, now);
    }

    private Account applyEntryWithRetry(UUID accountId, Money signedAmount) {
        return AccountEntryApplier.applyWithRetry(accountRepository, accountId, signedAmount);
    }

    private Transfer advance(Transfer transfer, TransferStatus status, Instant now) {
        Transfer updated = transfer.transitionTo(status, now);
        return transferRepository.save(updated);
    }

    private void audit(UUID aggregateId, String eventType, Instant now, String details) {
        auditEventRepository.record(new AuditEvent(UUID.randomUUID(), eventType, aggregateId, now, details));
    }
}
