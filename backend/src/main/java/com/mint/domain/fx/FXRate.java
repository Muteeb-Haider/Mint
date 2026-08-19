package com.mint.domain.fx;

import com.mint.domain.money.Currency;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * A bid/ask-quoted exchange rate between two currencies at a point in time.
 *
 * <p>{@code bid} is what the system pays for one unit of {@code quote}
 * currency; {@code ask} is what it charges. Real market makers always quote
 * a spread rather than a single rate, so MINT's synthetic provider does
 * too — {@link DeterministicFxRateProvider} documents exactly how these
 * numbers are generated.
 */
public record FXRate(Currency base, Currency quote, BigDecimal mid, BigDecimal bid, BigDecimal ask, Instant asOf) {

    public FXRate {
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(quote, "quote");
        Objects.requireNonNull(mid, "mid");
        Objects.requireNonNull(bid, "bid");
        Objects.requireNonNull(ask, "ask");
        Objects.requireNonNull(asOf, "asOf");
        if (base == quote) {
            throw new IllegalArgumentException("base and quote currency must differ");
        }
        if (bid.compareTo(ask) > 0) {
            throw new IllegalArgumentException("bid must not exceed ask");
        }
    }
}
