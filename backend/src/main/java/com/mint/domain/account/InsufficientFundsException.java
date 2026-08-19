package com.mint.domain.account;

import com.mint.domain.money.Money;

import java.util.UUID;

public final class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException(UUID accountId, Money currentBalance, Money attemptedChange) {
        super("Account %s has balance %s, cannot apply change %s without going negative"
                .formatted(accountId, currentBalance, attemptedChange));
    }
}
