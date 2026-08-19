package com.mint.infrastructure.web.dto;

import com.mint.domain.transfer.Transfer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferResponse(
        UUID id,
        String status,
        UUID senderAccountId,
        UUID receiverAccountId,
        BigDecimal requestedAmount,
        String requestedCurrency,
        BigDecimal feeAmount,
        UUID fxQuoteId,
        BigDecimal receiveAmount,
        String receiveCurrency,
        String failureReason,
        UUID riskDecisionId,
        Instant createdAt,
        Instant updatedAt) {

    public static TransferResponse from(Transfer transfer) {
        return new TransferResponse(
                transfer.id(),
                transfer.status().name(),
                transfer.senderAccountId(),
                transfer.receiverAccountId(),
                transfer.requestedAmount().amount(),
                transfer.requestedAmount().currency().name(),
                transfer.feeAmount().amount(),
                transfer.fxQuoteId().orElse(null),
                transfer.receiveAmount().amount(),
                transfer.receiveAmount().currency().name(),
                transfer.failureReason().orElse(null),
                transfer.riskDecisionId().orElse(null),
                transfer.createdAt(),
                transfer.updatedAt());
    }
}
