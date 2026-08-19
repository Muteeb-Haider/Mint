package com.mint.application.service;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.AuditEventRepository;
import com.mint.application.port.FxQuoteRepository;
import com.mint.application.port.IdempotencyStore;
import com.mint.application.port.IdempotencyStore.ClaimOutcome;
import com.mint.application.port.LedgerRepository;
import com.mint.application.port.RiskDecisionRepository;
import com.mint.application.port.TransferRepository;
import com.mint.domain.account.Account;
import com.mint.domain.account.AccountStatus;
import com.mint.domain.audit.AuditEvent;
import com.mint.domain.fee.FeeEngine;
import com.mint.domain.fx.FXQuote;
import com.mint.domain.fx.QuoteExpiredException;
import com.mint.domain.idempotency.IdempotencyKeyConflictException;
import com.mint.domain.idempotency.IdempotencyStatus;
import com.mint.domain.money.Money;
import com.mint.domain.risk.RiskContext;
import com.mint.domain.risk.RiskDecision;
import com.mint.domain.risk.RiskDecisionOutcome;
import com.mint.domain.risk.RiskEngine;
import com.mint.domain.transfer.Transfer;
import com.mint.domain.transfer.TransferStatus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Orchestrates a transfer end to end: idempotency claim, account and
 * (optional) FX quote validation, risk scoring, and — for the {@code
 * ALLOW} outcome — handing off to {@link LedgerPoster} to post the ledger
 * transaction and complete the transfer. A {@code REVIEW} outcome instead
 * stops at {@code REQUIRES_REVIEW}; see {@link TransferReviewService} for
 * how a human decision resumes it.
 *
 * <p><b>Idempotency:</b> {@link IdempotencyStore#claim} is attempted first.
 * Losing the race against an {@code IN_PROGRESS} record throws {@link
 * TransferInProgressException} (ask the caller to retry shortly); against a
 * {@code COMPLETED} record, the original transfer is returned unchanged —
 * no new ledger activity happens. Winning the race (fresh key, or a key
 * whose prior attempt failed/expired) proceeds to execute.
 *
 * <p><b>Business failure vs. operational failure:</b> a transfer that is
 * correctly rejected (insufficient funds, expired quote, blocked by risk)
 * is a well-defined, successful outcome of the idempotency key — retries
 * must keep returning that same {@code FAILED} transfer, not re-attempt it.
 * Only genuinely unexpected exceptions mark the idempotency record itself
 * as failed, making the key available for a fresh attempt.
 *
 * <p><b>Concurrency:</b> account balance changes go through {@code
 * LedgerPoster#applyEntryWithRetry}, which re-reads and retries on a
 * version conflict — see {@code DECISIONS.md#optimistic-locking}.
 */
public final class CreateTransferService {

    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final FxQuoteRepository fxQuoteRepository;
    private final RiskDecisionRepository riskDecisionRepository;
    private final AuditEventRepository auditEventRepository;
    private final IdempotencyStore idempotencyStore;
    private final FeeEngine feeEngine;
    private final RiskEngine riskEngine;
    private final Clock clock;
    private final LedgerPoster ledgerPoster;

    public CreateTransferService(
            AccountRepository accountRepository,
            LedgerRepository ledgerRepository,
            TransferRepository transferRepository,
            FxQuoteRepository fxQuoteRepository,
            RiskDecisionRepository riskDecisionRepository,
            AuditEventRepository auditEventRepository,
            IdempotencyStore idempotencyStore,
            FeeEngine feeEngine,
            RiskEngine riskEngine,
            Clock clock) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.fxQuoteRepository = fxQuoteRepository;
        this.riskDecisionRepository = riskDecisionRepository;
        this.auditEventRepository = auditEventRepository;
        this.idempotencyStore = idempotencyStore;
        this.feeEngine = feeEngine;
        this.riskEngine = riskEngine;
        this.clock = clock;
        this.ledgerPoster = new LedgerPoster(accountRepository, ledgerRepository, transferRepository, auditEventRepository, clock);
    }

    public Transfer execute(CreateTransferCommand command) {
        Instant now = clock.instant();
        String fingerprint = RequestFingerprint.of(
                command.senderAccountId(), command.receiverAccountId(), command.requestedAmount(), command.fxQuoteId());

        ClaimOutcome claim = idempotencyStore.claim(command.idempotencyKey(), fingerprint, now, IDEMPOTENCY_TTL);

        if (!claim.wonRace()) {
            if (!claim.record().matchesFingerprint(fingerprint)) {
                throw new IdempotencyKeyConflictException(command.idempotencyKey());
            }
            if (claim.record().status() == IdempotencyStatus.COMPLETED) {
                UUID existingTransferId = UUID.fromString(claim.record().resultReference());
                return transferRepository
                        .findById(existingTransferId)
                        .orElseThrow(() -> new IllegalStateException(
                                "Idempotency record points at missing transfer " + existingTransferId));
            }
            throw new TransferInProgressException(command.idempotencyKey());
        }

        try {
            Transfer transfer = executeNewTransfer(command, now);
            idempotencyStore.complete(command.idempotencyKey(), transfer.id().toString(), clock.instant());
            return transfer;
        } catch (RuntimeException operationalFailure) {
            idempotencyStore.fail(command.idempotencyKey(), clock.instant());
            throw operationalFailure;
        }
    }

    private Transfer executeNewTransfer(CreateTransferCommand command, Instant now) {
        UUID transferId = UUID.randomUUID();
        Account sender = accountRepository.findById(command.senderAccountId())
                .orElseThrow(() -> new AccountNotFoundException(command.senderAccountId()));
        Account receiver = accountRepository.findById(command.receiverAccountId())
                .orElseThrow(() -> new AccountNotFoundException(command.receiverAccountId()));

        Money fee = feeEngine.calculate(command.requestedAmount());
        boolean crossCurrency = sender.currency() != receiver.currency();
        Money receiveAmount;
        UUID fxQuoteId = null;

        if (crossCurrency) {
            if (command.fxQuoteId() == null) {
                throw new FxQuoteRequiredException();
            }
            FXQuote quote = fxQuoteRepository
                    .findById(command.fxQuoteId())
                    .orElseThrow(() -> new FxQuoteNotFoundException(command.fxQuoteId()));
            if (quote.baseCurrency() != sender.currency() || quote.quoteCurrency() != receiver.currency()) {
                throw new FxQuoteMismatchException(quote.id(), "currency pair does not match sender/receiver accounts");
            }
            if (!quote.baseAmount().equals(command.requestedAmount())) {
                throw new FxQuoteMismatchException(quote.id(), "quote was priced for a different amount");
            }
            fxQuoteId = quote.id();
            receiveAmount = quote.quotedAmount();
        } else {
            receiveAmount = command.requestedAmount();
        }

        Transfer transfer = Transfer.create(
                transferId,
                command.idempotencyKey(),
                sender.id(),
                receiver.id(),
                command.requestedAmount(),
                fee,
                fxQuoteId,
                receiveAmount,
                now);
        transfer = transferRepository.save(transfer);
        audit(transfer.id(), "TransferCreated", now, "requested=%s fee=%s".formatted(command.requestedAmount(), fee));

        transfer = advance(transfer, TransferStatus.VALIDATING, now);

        if (crossCurrency) {
            FXQuote quote = fxQuoteRepository.findById(fxQuoteId).orElseThrow();
            try {
                quote.requireNotExpired(now);
            } catch (QuoteExpiredException e) {
                return ledgerPoster.failTransfer(transfer, e.getMessage(), now);
            }
            if (sender.status() != AccountStatus.ACTIVE) {
                return ledgerPoster.failTransfer(transfer, "Sender account is not active", now);
            }
            if (!fxQuoteRepository.markConsumed(quote.id())) {
                return ledgerPoster.failTransfer(transfer, "FX quote already used", now);
            }
        } else if (sender.status() != AccountStatus.ACTIVE) {
            return ledgerPoster.failTransfer(transfer, "Sender account is not active", now);
        }

        transfer = advance(transfer, TransferStatus.RISK_CHECK, now);

        RiskContext riskContext = buildRiskContext(sender, receiver, transfer, now);
        RiskDecision decision = riskEngine.evaluate(riskContext, UUID.randomUUID(), now);
        riskDecisionRepository.save(decision);
        transfer = transfer.withRiskDecision(decision.id());
        transfer = transferRepository.save(transfer);
        audit(transfer.id(), "RiskAssessmentCompleted", now, "score=%d outcome=%s".formatted(decision.score(), decision.outcome()));

        if (decision.outcome() == RiskDecisionOutcome.BLOCK) {
            return ledgerPoster.failTransfer(transfer, "Blocked by risk engine (score=%d)".formatted(decision.score()), now);
        }
        if (decision.outcome() == RiskDecisionOutcome.REVIEW) {
            transfer = advance(transfer, TransferStatus.REQUIRES_REVIEW, now);
            audit(transfer.id(), "TransferRequiresReview", now, "score=%d".formatted(decision.score()));
            return transfer;
        }

        return ledgerPoster.processAndComplete(transfer, sender, receiver, now);
    }

    private RiskContext buildRiskContext(Account sender, Account receiver, Transfer transfer, Instant now) {
        boolean newBeneficiary = !transferRepository.existsCompletedBetween(sender.id(), receiver.id());
        int recentTransfers = transferRepository.countBySenderSince(sender.id(), now.minus(Duration.ofHours(1)));
        int recentFailures = transferRepository.countFailedBySenderSince(sender.id(), now.minus(Duration.ofHours(24)));
        long accountAgeDays = Duration.between(sender.createdAt(), now).toDays();
        return new RiskContext(
                transfer.id(), sender.id(), transfer.totalDebit(), newBeneficiary, recentTransfers, recentFailures, accountAgeDays);
    }

    private Transfer advance(Transfer transfer, TransferStatus status, Instant now) {
        Transfer updated = transfer.transitionTo(status, now);
        return transferRepository.save(updated);
    }

    private void audit(UUID aggregateId, String eventType, Instant now, String details) {
        auditEventRepository.record(new AuditEvent(UUID.randomUUID(), eventType, aggregateId, now, details));
    }
}
