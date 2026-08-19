package com.mint.application.service;

import com.mint.domain.money.Currency;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Deterministic ids for MINT's per-currency system accounts (see {@code
 * com.mint.domain.account.AccountType}), derived from a name rather than
 * randomly generated so every part of the system — services, tests, the
 * Postgres seed migration — can compute the same id without a lookup.
 */
public final class SystemAccountIds {

    private SystemAccountIds() {}

    public static UUID fxClearing(Currency currency) {
        return UUID.nameUUIDFromBytes(("mint.system.fx-clearing." + currency).getBytes(StandardCharsets.UTF_8));
    }

    public static UUID feeRevenue(Currency currency) {
        return UUID.nameUUIDFromBytes(("mint.system.fee-revenue." + currency).getBytes(StandardCharsets.UTF_8));
    }

    public static UUID seed(Currency currency) {
        return UUID.nameUUIDFromBytes(("mint.system.seed." + currency).getBytes(StandardCharsets.UTF_8));
    }
}
