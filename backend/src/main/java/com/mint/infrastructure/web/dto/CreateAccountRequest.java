package com.mint.infrastructure.web.dto;

import com.mint.domain.money.Currency;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateAccountRequest(@NotNull UUID ownerId, @NotNull Currency currency) {}
