package com.mint.infrastructure.web.dto;

import com.mint.domain.money.Currency;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateTransferRequest(
        @NotNull UUID senderAccountId,
        @NotNull UUID receiverAccountId,
        @NotNull @Positive BigDecimal amount,
        @NotNull Currency currency,
        UUID fxQuoteId) {}
