package com.mint.domain.risk;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.util.EnumMap;
import java.util.Map;

/** Configurable thresholds the risk engine's rules compare against. */
public record RiskThresholds(
        Map<Currency, Money> unusualAmountThreshold,
        int rapidFrequencyCountPerHour,
        int failedAttemptsThreshold,
        long newAccountAgeDays) {

    public RiskThresholds {
        unusualAmountThreshold = Map.copyOf(unusualAmountThreshold);
    }

    /** Illustrative demo thresholds, not a claimed real fraud-detection calibration. */
    public static RiskThresholds standard() {
        Map<Currency, Money> thresholds = new EnumMap<>(Currency.class);
        thresholds.put(Currency.EUR, Money.of("10000.00", Currency.EUR));
        thresholds.put(Currency.USD, Money.of("10000.00", Currency.USD));
        thresholds.put(Currency.CHF, Money.of("10000.00", Currency.CHF));
        thresholds.put(Currency.GBP, Money.of("9000.00", Currency.GBP));
        thresholds.put(Currency.HUF, Money.of("3900000.00", Currency.HUF));
        thresholds.put(Currency.JPY, Money.of("1600000", Currency.JPY));
        return new RiskThresholds(thresholds, 5, 2, 7);
    }
}
