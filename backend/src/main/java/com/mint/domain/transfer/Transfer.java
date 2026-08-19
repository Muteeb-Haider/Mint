package com.mint.domain.transfer;

import com.mint.domain.money.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A request to move money from one account to another, tracked through the
 * lifecycle defined by {@link TransferStateMachine}.
 *
 * <p>{@code requestedAmount} is what the sender asked to send, in the
 * sender's currency, before fees. {@code feeAmount} (also in the sender's
 * currency — see {@code com.mint.domain.fee.FeeEngine}) is charged on top,
 * so the sender's account is debited {@code requestedAmount + feeAmount}
 * (see {@link #totalDebit()}). {@code receiveAmount} is what lands in the
 * receiver's account, in the receiver's currency — equal to {@code
 * requestedAmount} for a same-currency transfer, or the FX-converted amount
 * from {@code fxQuoteId} otherwise.
 */
public final class Transfer {

    private final UUID id;
    private final String idempotencyKey;
    private final UUID senderAccountId;
    private final UUID receiverAccountId;
    private final Money requestedAmount;
    private final Money feeAmount;
    private final UUID fxQuoteId;
    private final Money receiveAmount;
    private final TransferStatus status;
    private final String failureReason;
    private final UUID riskDecisionId;
    private final UUID ledgerTransactionId;
    private final Instant createdAt;
    private final Instant updatedAt;

    private Transfer(
            UUID id,
            String idempotencyKey,
            UUID senderAccountId,
            UUID receiverAccountId,
            Money requestedAmount,
            Money feeAmount,
            UUID fxQuoteId,
            Money receiveAmount,
            TransferStatus status,
            String failureReason,
            UUID riskDecisionId,
            UUID ledgerTransactionId,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.idempotencyKey = idempotencyKey;
        this.senderAccountId = senderAccountId;
        this.receiverAccountId = receiverAccountId;
        this.requestedAmount = requestedAmount;
        this.feeAmount = feeAmount;
        this.fxQuoteId = fxQuoteId;
        this.receiveAmount = receiveAmount;
        this.status = status;
        this.failureReason = failureReason;
        this.riskDecisionId = riskDecisionId;
        this.ledgerTransactionId = ledgerTransactionId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Transfer create(
            UUID id,
            String idempotencyKey,
            UUID senderAccountId,
            UUID receiverAccountId,
            Money requestedAmount,
            Money feeAmount,
            UUID fxQuoteId,
            Money receiveAmount,
            Instant createdAt) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(senderAccountId, "senderAccountId");
        Objects.requireNonNull(receiverAccountId, "receiverAccountId");
        Objects.requireNonNull(requestedAmount, "requestedAmount");
        Objects.requireNonNull(feeAmount, "feeAmount");
        Objects.requireNonNull(receiveAmount, "receiveAmount");
        Objects.requireNonNull(createdAt, "createdAt");
        if (senderAccountId.equals(receiverAccountId)) {
            throw new IllegalArgumentException("A transfer cannot send to the same account");
        }
        if (!requestedAmount.isPositive()) {
            throw new IllegalArgumentException("requestedAmount must be positive");
        }
        if (feeAmount.isNegative()) {
            throw new IllegalArgumentException("feeAmount must not be negative");
        }
        if (feeAmount.currency() != requestedAmount.currency()) {
            throw new IllegalArgumentException("feeAmount must be in the sender's currency");
        }
        boolean crossCurrency = requestedAmount.currency() != receiveAmount.currency();
        if (crossCurrency && fxQuoteId == null) {
            throw new IllegalArgumentException("A cross-currency transfer requires an fxQuoteId");
        }
        if (!crossCurrency && fxQuoteId != null) {
            throw new IllegalArgumentException("A same-currency transfer must not reference an fxQuoteId");
        }
        return new Transfer(
                id,
                idempotencyKey,
                senderAccountId,
                receiverAccountId,
                requestedAmount,
                feeAmount,
                fxQuoteId,
                receiveAmount,
                TransferStatus.CREATED,
                null,
                null,
                null,
                createdAt,
                createdAt);
    }

    /**
     * Rebuilds a transfer exactly as read from storage, including its
     * current status — unlike every other factory here, this deliberately
     * bypasses {@link TransferStateMachine}: a row loaded from the database
     * already reached its current status through a validated sequence of
     * transitions when it was originally written, so re-validating that
     * history here would be redundant (and impossible, since only the
     * final state is stored). Only persistence adapters should call this.
     */
    public static Transfer reconstitute(
            UUID id,
            String idempotencyKey,
            UUID senderAccountId,
            UUID receiverAccountId,
            Money requestedAmount,
            Money feeAmount,
            UUID fxQuoteId,
            Money receiveAmount,
            TransferStatus status,
            String failureReason,
            UUID riskDecisionId,
            UUID ledgerTransactionId,
            Instant createdAt,
            Instant updatedAt) {
        return new Transfer(
                id,
                idempotencyKey,
                senderAccountId,
                receiverAccountId,
                requestedAmount,
                feeAmount,
                fxQuoteId,
                receiveAmount,
                status,
                failureReason,
                riskDecisionId,
                ledgerTransactionId,
                createdAt,
                updatedAt);
    }

    public Transfer transitionTo(TransferStatus newStatus, Instant at) {
        TransferStateMachine.transition(status, newStatus);
        return new Transfer(
                id,
                idempotencyKey,
                senderAccountId,
                receiverAccountId,
                requestedAmount,
                feeAmount,
                fxQuoteId,
                receiveAmount,
                newStatus,
                newStatus == TransferStatus.FAILED ? failureReason : null,
                riskDecisionId,
                ledgerTransactionId,
                createdAt,
                at);
    }

    public Transfer fail(String reason, Instant at) {
        Objects.requireNonNull(reason, "reason");
        TransferStateMachine.transition(status, TransferStatus.FAILED);
        return new Transfer(
                id,
                idempotencyKey,
                senderAccountId,
                receiverAccountId,
                requestedAmount,
                feeAmount,
                fxQuoteId,
                receiveAmount,
                TransferStatus.FAILED,
                reason,
                riskDecisionId,
                ledgerTransactionId,
                createdAt,
                at);
    }

    public Transfer withRiskDecision(UUID riskDecisionId) {
        return new Transfer(
                id,
                idempotencyKey,
                senderAccountId,
                receiverAccountId,
                requestedAmount,
                feeAmount,
                fxQuoteId,
                receiveAmount,
                status,
                failureReason,
                riskDecisionId,
                ledgerTransactionId,
                createdAt,
                updatedAt);
    }

    public Transfer withLedgerTransaction(UUID ledgerTransactionId) {
        return new Transfer(
                id,
                idempotencyKey,
                senderAccountId,
                receiverAccountId,
                requestedAmount,
                feeAmount,
                fxQuoteId,
                receiveAmount,
                status,
                failureReason,
                riskDecisionId,
                ledgerTransactionId,
                createdAt,
                updatedAt);
    }

    public Money totalDebit() {
        return requestedAmount.add(feeAmount);
    }

    public UUID id() {
        return id;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    public UUID senderAccountId() {
        return senderAccountId;
    }

    public UUID receiverAccountId() {
        return receiverAccountId;
    }

    public Money requestedAmount() {
        return requestedAmount;
    }

    public Money feeAmount() {
        return feeAmount;
    }

    public Optional<UUID> fxQuoteId() {
        return Optional.ofNullable(fxQuoteId);
    }

    public Money receiveAmount() {
        return receiveAmount;
    }

    public TransferStatus status() {
        return status;
    }

    public Optional<String> failureReason() {
        return Optional.ofNullable(failureReason);
    }

    public Optional<UUID> riskDecisionId() {
        return Optional.ofNullable(riskDecisionId);
    }

    public Optional<UUID> ledgerTransactionId() {
        return Optional.ofNullable(ledgerTransactionId);
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
