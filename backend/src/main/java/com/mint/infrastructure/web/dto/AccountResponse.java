package com.mint.infrastructure.web.dto;

import com.mint.domain.account.Account;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(
        UUID id, UUID ownerId, String type, String currency, String status, BigDecimal balance, long version, Instant createdAt) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.id(),
                account.ownerId(),
                account.type().name(),
                account.currency().name(),
                account.status().name(),
                account.balance().amount(),
                account.version(),
                account.createdAt());
    }
}
