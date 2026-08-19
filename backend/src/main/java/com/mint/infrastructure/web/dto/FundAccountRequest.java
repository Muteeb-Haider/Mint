package com.mint.infrastructure.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/** Demo-only: MINT has no real deposit/card-topup integration, so this is how a test account gets a starting balance. */
public record FundAccountRequest(@NotNull @Positive BigDecimal amount) {}
