package com.mint.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transfers")
public class TransferEntity {

    @Id
    private UUID id;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "sender_account_id", nullable = false)
    private UUID senderAccountId;

    @Column(name = "receiver_account_id", nullable = false)
    private UUID receiverAccountId;

    @Column(name = "requested_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal requestedAmount;

    @Column(name = "requested_currency", nullable = false, length = 3)
    private String requestedCurrency;

    @Column(name = "fee_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal feeAmount;

    @Column(name = "fx_quote_id")
    private UUID fxQuoteId;

    @Column(name = "receive_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal receiveAmount;

    @Column(name = "receive_currency", nullable = false, length = 3)
    private String receiveCurrency;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "risk_decision_id")
    private UUID riskDecisionId;

    @Column(name = "ledger_transaction_id")
    private UUID ledgerTransactionId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TransferEntity() {}

    public TransferEntity(
            UUID id,
            String idempotencyKey,
            UUID senderAccountId,
            UUID receiverAccountId,
            BigDecimal requestedAmount,
            String requestedCurrency,
            BigDecimal feeAmount,
            UUID fxQuoteId,
            BigDecimal receiveAmount,
            String receiveCurrency,
            String status,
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
        this.requestedCurrency = requestedCurrency;
        this.feeAmount = feeAmount;
        this.fxQuoteId = fxQuoteId;
        this.receiveAmount = receiveAmount;
        this.receiveCurrency = receiveCurrency;
        this.status = status;
        this.failureReason = failureReason;
        this.riskDecisionId = riskDecisionId;
        this.ledgerTransactionId = ledgerTransactionId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public UUID getSenderAccountId() {
        return senderAccountId;
    }

    public UUID getReceiverAccountId() {
        return receiverAccountId;
    }

    public BigDecimal getRequestedAmount() {
        return requestedAmount;
    }

    public String getRequestedCurrency() {
        return requestedCurrency;
    }

    public BigDecimal getFeeAmount() {
        return feeAmount;
    }

    public UUID getFxQuoteId() {
        return fxQuoteId;
    }

    public BigDecimal getReceiveAmount() {
        return receiveAmount;
    }

    public String getReceiveCurrency() {
        return receiveCurrency;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public UUID getRiskDecisionId() {
        return riskDecisionId;
    }

    public void setRiskDecisionId(UUID riskDecisionId) {
        this.riskDecisionId = riskDecisionId;
    }

    public UUID getLedgerTransactionId() {
        return ledgerTransactionId;
    }

    public void setLedgerTransactionId(UUID ledgerTransactionId) {
        this.ledgerTransactionId = ledgerTransactionId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
