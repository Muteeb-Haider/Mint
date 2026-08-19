package com.mint.domain.money;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void roundsToTheCurrencysMinorUnitScale() {
        Money eur = Money.of("10.005", Currency.EUR);
        // HALF_EVEN: 10.005 -> 10.00 (5 rounds to the nearest even digit, 0)
        assertThat(eur.amount()).isEqualByComparingTo("10.00");

        Money jpy = Money.of("1500.7", Currency.JPY);
        assertThat(jpy.amount()).isEqualByComparingTo("1501");
    }

    @Test
    void addAndSubtractRequireMatchingCurrency() {
        Money tenEur = Money.of("10.00", Currency.EUR);
        Money fiveUsd = Money.of("5.00", Currency.USD);

        assertThatThrownBy(() -> tenEur.add(fiveUsd)).isInstanceOf(CurrencyMismatchException.class);
        assertThatThrownBy(() -> tenEur.subtract(fiveUsd)).isInstanceOf(CurrencyMismatchException.class);
    }

    @Test
    void addSubtractNegateAreExact() {
        Money a = Money.of("100.50", Currency.EUR);
        Money b = Money.of("30.25", Currency.EUR);

        assertThat(a.add(b)).isEqualTo(Money.of("130.75", Currency.EUR));
        assertThat(a.subtract(b)).isEqualTo(Money.of("70.25", Currency.EUR));
        assertThat(a.negate()).isEqualTo(Money.of("-100.50", Currency.EUR));
    }

    @Test
    void multiplyRoundsUsingTheRequestedMode() {
        Money amount = Money.of("100.00", Currency.EUR);
        // 100.00 * 0.025 = 2.500 -> HALF_UP -> 2.50; here we assert a case where
        // rounding mode actually changes the outcome, using a repeating factor.
        Money oneThird = amount.multiply(new BigDecimal("0.333333"), RoundingMode.HALF_UP);
        assertThat(oneThird).isEqualTo(Money.of("33.33", Currency.EUR));

        Money oneThirdDown = amount.multiply(new BigDecimal("0.336"), RoundingMode.DOWN);
        assertThat(oneThirdDown).isEqualTo(Money.of("33.60", Currency.EUR));
    }

    @Test
    void signAndComparisonHelpers() {
        Money positive = Money.of("1.00", Currency.EUR);
        Money negative = Money.of("-1.00", Currency.EUR);
        Money zero = Money.zero(Currency.EUR);

        assertThat(positive.isPositive()).isTrue();
        assertThat(negative.isNegative()).isTrue();
        assertThat(zero.isZero()).isTrue();
        assertThat(positive.isGreaterThan(negative)).isTrue();
        assertThat(negative.isLessThan(positive)).isTrue();
        assertThat(positive.isGreaterThanOrEqualTo(positive)).isTrue();
    }

    @Test
    void equalsIsValueBased() {
        assertThat(Money.of("10.00", Currency.EUR)).isEqualTo(Money.of(new BigDecimal("10.00"), Currency.EUR));
        assertThat(Money.of("10.00", Currency.EUR)).isNotEqualTo(Money.of("10.00", Currency.USD));
    }
}
