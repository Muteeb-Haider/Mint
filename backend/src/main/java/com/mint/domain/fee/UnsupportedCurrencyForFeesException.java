package com.mint.domain.fee;

import com.mint.domain.money.Currency;

public final class UnsupportedCurrencyForFeesException extends RuntimeException {

    public UnsupportedCurrencyForFeesException(Currency currency) {
        super("No fee rule configured for currency " + currency);
    }
}
