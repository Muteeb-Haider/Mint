package com.mint.domain.fx;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.math.BigDecimal;

/** Converts a {@link Money} amount into another currency at a given rate, rounding per {@link Money}'s default rule. */
public final class FxConversion {

    private FxConversion() {}

    public static Money convert(Money amount, BigDecimal rate, Currency targetCurrency) {
        BigDecimal converted = amount.amount().multiply(rate);
        return Money.of(converted, targetCurrency);
    }
}
