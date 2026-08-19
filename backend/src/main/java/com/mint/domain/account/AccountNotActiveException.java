package com.mint.domain.account;

import java.util.UUID;

public final class AccountNotActiveException extends RuntimeException {

    public AccountNotActiveException(UUID accountId, AccountStatus status) {
        super("Account %s is %s, not ACTIVE".formatted(accountId, status));
    }
}
