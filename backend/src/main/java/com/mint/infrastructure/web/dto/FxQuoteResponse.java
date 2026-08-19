package com.mint.infrastructure.web.dto;

import com.mint.domain.fx.FXQuote;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FxQuoteResponse(
        UUID id, String baseCurrency, String quoteCurrency, BigDecimal baseAmount, BigDecimal rate, BigDecimal quotedAmount, Instant createdAt, Instant expiresAt) {

    public static FxQuoteResponse from(FXQuote quote) {
        return new FxQuoteResponse(
                quote.id(),
                quote.baseCurrency().name(),
                quote.quoteCurrency().name(),
                quote.baseAmount().amount(),
                quote.rate(),
                quote.quotedAmount().amount(),
                quote.createdAt(),
                quote.expiresAt());
    }
}
