package com.mint.domain.fee;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

/**
 * Computes the fee for a transfer by dispatching to the {@link FeeRule}
 * configured for the send amount's currency.
 */
public final class FeeEngine {

    private final Map<Currency, FeeRule> rules;

    public FeeEngine(Map<Currency, FeeRule> rules) {
        this.rules = new EnumMap<>(rules);
    }

    /**
     * A demo fee schedule (0.5% of the send amount, floored at a per-currency
     * minimum, no fixed component) — illustrative of what a configurable
     * schedule looks like, not a claimed real-world pricing model.
     */
    public static FeeEngine standard() {
        Map<Currency, FeeRule> rules = new EnumMap<>(Currency.class);
        BigDecimal halfPercent = new BigDecimal("0.005");
        rules.put(Currency.EUR, new FeeRule(Currency.EUR, Money.zero(Currency.EUR), halfPercent, Money.of("1.00", Currency.EUR)));
        rules.put(Currency.USD, new FeeRule(Currency.USD, Money.zero(Currency.USD), halfPercent, Money.of("1.00", Currency.USD)));
        rules.put(Currency.GBP, new FeeRule(Currency.GBP, Money.zero(Currency.GBP), halfPercent, Money.of("0.90", Currency.GBP)));
        rules.put(Currency.CHF, new FeeRule(Currency.CHF, Money.zero(Currency.CHF), halfPercent, Money.of("1.00", Currency.CHF)));
        rules.put(Currency.HUF, new FeeRule(Currency.HUF, Money.zero(Currency.HUF), halfPercent, Money.of("350.00", Currency.HUF)));
        rules.put(Currency.JPY, new FeeRule(Currency.JPY, Money.zero(Currency.JPY), halfPercent, Money.of("150", Currency.JPY)));
        return new FeeEngine(rules);
    }

    public Money calculate(Money amount) {
        FeeRule rule = rules.get(amount.currency());
        if (rule == null) {
            throw new UnsupportedCurrencyForFeesException(amount.currency());
        }
        return rule.apply(amount);
    }
}
