package com.mint.application.service;

import com.mint.domain.money.Money;

import java.util.Objects;
import java.util.UUID;

public record CreateTransferCommand(
        String idempotencyKey, UUID senderAccountId, UUID receiverAccountId, Money requestedAmount, UUID fxQuoteId) {

    public CreateTransferCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(senderAccountId, "senderAccountId");
        Objects.requireNonNull(receiverAccountId, "receiverAccountId");
        Objects.requireNonNull(requestedAmount, "requestedAmount");
        if (idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotencyKey must not be blank");
        }
    }
}
