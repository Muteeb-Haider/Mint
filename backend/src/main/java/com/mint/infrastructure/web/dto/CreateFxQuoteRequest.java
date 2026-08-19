package com.mint.infrastructure.web.dto;

import com.mint.domain.money.Currency;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CreateFxQuoteRequest(@NotNull Currency baseCurrency, @NotNull Currency quoteCurrency, @NotNull @Positive BigDecimal baseAmount) {}
