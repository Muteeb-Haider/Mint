package com.mint.domain.fee;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeeEngineTest {

    @Test
    void percentageFeeAppliesWhenAboveTheMinimum() {
        FeeEngine engine = FeeEngine.standard();

        // 500.00 * 0.5% = 2.50, which is above the 1.00 EUR minimum.
        assertThat(engine.calculate(Money.of("500.00", Currency.EUR))).isEqualTo(Money.of("2.50", Currency.EUR));
    }

    @Test
    void minimumFeeAppliesWhenThePercentageWouldBeLower() {
        FeeEngine engine = FeeEngine.standard();

        // 50.00 * 0.5% = 0.25, below the 1.00 EUR minimum -> minimum wins.
        assertThat(engine.calculate(Money.of("50.00", Currency.EUR))).isEqualTo(Money.of("1.00", Currency.EUR));
    }

    @Test
    void currencySpecificRulesProduceDifferentFees() {
        FeeEngine engine = FeeEngine.standard();

        Money eurFee = engine.calculate(Money.of("10.00", Currency.EUR));
        Money hufFee = engine.calculate(Money.of("10.00", Currency.HUF));

        assertThat(eurFee).isEqualTo(Money.of("1.00", Currency.EUR));
        assertThat(hufFee).isEqualTo(Money.of("350.00", Currency.HUF));
    }

    @Test
    void unconfiguredCurrencyThrows() {
        FeeEngine engine = new FeeEngine(Map.of(
                Currency.EUR, new FeeRule(Currency.EUR, Money.zero(Currency.EUR), new BigDecimal("0.01"), Money.of("1.00", Currency.EUR))));

        assertThatThrownBy(() -> engine.calculate(Money.of("10.00", Currency.USD)))
                .isInstanceOf(UnsupportedCurrencyForFeesException.class);
    }

    @Test
    void fixedComponentIsAddedBeforeComparingToMinimum() {
        FeeRule rule = new FeeRule(
                Currency.EUR, Money.of("0.30", Currency.EUR), new BigDecimal("0.01"), Money.of("1.00", Currency.EUR));
        FeeEngine engine = new FeeEngine(Map.of(Currency.EUR, rule));

        // fixed 0.30 + 1% of 50 = 0.50 -> total 0.80, still below the 1.00 minimum.
        assertThat(engine.calculate(Money.of("50.00", Currency.EUR))).isEqualTo(Money.of("1.00", Currency.EUR));

        // fixed 0.30 + 1% of 200 = 2.00 -> total 2.30, above the minimum.
        assertThat(engine.calculate(Money.of("200.00", Currency.EUR))).isEqualTo(Money.of("2.30", Currency.EUR));
    }

    @Test
    void feeRuleRejectsMismatchedCurrency() {
        FeeRule rule = new FeeRule(
                Currency.EUR, Money.zero(Currency.EUR), new BigDecimal("0.01"), Money.of("1.00", Currency.EUR));

        assertThatThrownBy(() -> rule.apply(Money.of("10.00", Currency.USD))).isInstanceOf(IllegalArgumentException.class);
    }
}
