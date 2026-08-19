package com.mint.application.service;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.AuditEventRepository;
import com.mint.application.port.LedgerRepository;
import com.mint.application.port.TransferRepository;
import com.mint.domain.account.Account;
import com.mint.domain.audit.AuditEvent;
import com.mint.domain.transfer.Transfer;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Resolves a transfer the risk engine sent to {@code REQUIRES_REVIEW}:
 * approving it resumes exactly the same ledger-posting path an {@code
 * ALLOW} decision would have taken (via {@link LedgerPoster}); rejecting
 * it fails the transfer with the reviewer's stated reason. Both are valid
 * transitions per {@code TransferStateMachine} — trying either from any
 * other status throws {@code InvalidTransferStateTransitionException}.
 */
public final class TransferReviewService {

    private final TransferRepository transferRepository;
    private final AccountRepository accountRepository;
    private final AuditEventRepository auditEventRepository;
    private final Clock clock;
    private final LedgerPoster ledgerPoster;

    public TransferReviewService(
            AccountRepository accountRepository,
            LedgerRepository ledgerRepository,
            TransferRepository transferRepository,
            AuditEventRepository auditEventRepository,
            Clock clock) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.auditEventRepository = auditEventRepository;
        this.clock = clock;
        this.ledgerPoster = new LedgerPoster(accountRepository, ledgerRepository, transferRepository, auditEventRepository, clock);
    }

    public Transfer approve(UUID transferId) {
        Transfer transfer = transferRepository.findById(transferId).orElseThrow(() -> new TransferNotFoundException(transferId));
        Account sender = accountRepository.findById(transfer.senderAccountId())
                .orElseThrow(() -> new AccountNotFoundException(transfer.senderAccountId()));
        Account receiver = accountRepository.findById(transfer.receiverAccountId())
                .orElseThrow(() -> new AccountNotFoundException(transfer.receiverAccountId()));

        Instant now = clock.instant();
        audit(transfer.id(), "TransferReviewApproved", now);
        return ledgerPoster.processAndComplete(transfer, sender, receiver, now);
    }

    public Transfer reject(UUID transferId, String reason) {
        Transfer transfer = transferRepository.findById(transferId).orElseThrow(() -> new TransferNotFoundException(transferId));
        Instant now = clock.instant();
        audit(transfer.id(), "TransferReviewRejected", now);
        return ledgerPoster.failTransfer(transfer, reason, now);
    }

    private void audit(UUID aggregateId, String eventType, Instant now) {
        auditEventRepository.record(new AuditEvent(UUID.randomUUID(), eventType, aggregateId, now, ""));
    }
}
