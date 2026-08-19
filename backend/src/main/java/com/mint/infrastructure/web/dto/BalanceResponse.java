package com.mint.infrastructure.web.dto;

import com.mint.domain.account.Account;

import java.math.BigDecimal;
import java.util.UUID;

public record BalanceResponse(UUID accountId, String currency, BigDecimal balance) {

    public static BalanceResponse from(Account account) {
        return new BalanceResponse(account.id(), account.currency().name(), account.balance().amount());
    }
}
