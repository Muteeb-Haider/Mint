package com.mint.domain.fx;

import com.mint.domain.money.Currency;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeterministicFxRateProviderTest {

    private final DeterministicFxRateProvider provider = new DeterministicFxRateProvider();
    private final Instant asOf = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void sameInputsAlwaysProduceTheSameRate() {
        FXRate first = provider.rateFor(Currency.EUR, Currency.USD, asOf);
        FXRate second = provider.rateFor(Currency.EUR, Currency.USD, asOf);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void rateChangesAcrossDifferentMinuteBuckets() {
        FXRate now = provider.rateFor(Currency.EUR, Currency.USD, asOf);
        FXRate muchLater = provider.rateFor(Currency.EUR, Currency.USD, asOf.plusSeconds(3600));

        // Not a hard guarantee two random draws differ, but across an hour of
        // independent minute buckets for this fixed seed set, they do.
        assertThat(now).isNotEqualTo(muchLater);
    }

    @Test
    void askIsAlwaysAtOrAboveBidAroundTheMid() {
        FXRate rate = provider.rateFor(Currency.EUR, Currency.HUF, asOf);

        assertThat(rate.ask()).isGreaterThan(rate.bid());
        assertThat(rate.mid()).isBetween(rate.bid(), rate.ask());
    }

    @Test
    void baseAndQuoteMustDiffer() {
        assertThatThrownBy(() -> provider.rateFor(Currency.EUR, Currency.EUR, asOf))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ratesAreRoughlyTriangulatedThroughEur() {
        // EUR/USD and EUR/GBP compose into an approximate GBP/USD, within the
        // tolerance introduced by independently-drifted legs.
        FXRate eurUsd = provider.rateFor(Currency.EUR, Currency.USD, asOf);
        FXRate eurGbp = provider.rateFor(Currency.EUR, Currency.GBP, asOf);
        FXRate gbpUsd = provider.rateFor(Currency.GBP, Currency.USD, asOf);

        java.math.BigDecimal impliedGbpUsd = eurUsd.mid().divide(eurGbp.mid(), new java.math.MathContext(6));
        java.math.BigDecimal diff = impliedGbpUsd.subtract(gbpUsd.mid()).abs();

        assertThat(diff.doubleValue()).isLessThan(0.01);
    }
}
