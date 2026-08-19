package com.mint.application.service;

import com.mint.application.port.AccountRepository;
import com.mint.domain.account.Account;
import com.mint.domain.account.AccountType;
import com.mint.domain.money.Currency;

import java.time.Instant;

/** Idempotently ensures the FX-clearing and fee-revenue system accounts exist for every supported currency. */
public final class SystemAccounts {

    private SystemAccounts() {}

    public static void ensureProvisioned(AccountRepository accountRepository, Instant now) {
        for (Currency currency : Currency.values()) {
            ensure(accountRepository, SystemAccountIds.fxClearing(currency), AccountType.SYSTEM_FX_CLEARING, currency, now);
            ensure(accountRepository, SystemAccountIds.feeRevenue(currency), AccountType.SYSTEM_FEE_REVENUE, currency, now);
            ensure(accountRepository, SystemAccountIds.seed(currency), AccountType.SYSTEM_SEED, currency, now);
        }
    }

    private static void ensure(AccountRepository repo, java.util.UUID id, AccountType type, Currency currency, Instant now) {
        if (repo.findById(id).isEmpty()) {
            repo.insert(Account.open(id, null, type, currency, now));
        }
    }
}
