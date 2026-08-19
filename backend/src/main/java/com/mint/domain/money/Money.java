package com.mint.domain.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * An immutable monetary amount in a specific currency.
 *
 * <p>Money is deliberately never represented as {@code double}/{@code float}:
 * binary floating point cannot exactly represent most decimal fractions
 * (e.g. 0.1), which silently corrupts running totals over many operations.
 * {@link Money} instead wraps {@link BigDecimal}, and every constructor and
 * arithmetic operation immediately rounds the result to the currency's
 * defined {@link Currency#minorUnitScale() scale} using {@link
 * RoundingMode#HALF_EVEN} ("banker's rounding") unless a caller explicitly
 * requests a different rounding mode (see {@link #multiply}, used by the
 * fee and FX engines where the applicable rounding rule is a business
 * decision, not a storage detail).
 *
 * <p>HALF_EVEN is used as the default because it doesn't statistically bias
 * sums up or down when the same rounding is applied repeatedly across many
 * transactions — the property that matters for a ledger that must sum to
 * zero.
 */
public final class Money implements Comparable<Money> {

    private final BigDecimal amount;
    private final Currency currency;

    private Money(BigDecimal amount, Currency currency) {
        this.amount = amount;
        this.currency = currency;
    }

    public static Money of(BigDecimal amount, Currency currency) {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
        return new Money(amount.setScale(currency.minorUnitScale(), RoundingMode.HALF_EVEN), currency);
    }

    public static Money of(String amount, Currency currency) {
        return of(new BigDecimal(amount), currency);
    }

    public static Money zero(Currency currency) {
        return of(BigDecimal.ZERO, currency);
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    public Money negate() {
        return new Money(amount.negate(), currency);
    }

    /**
     * Multiplies by an arbitrary-precision factor (e.g. an FX rate or a fee
     * percentage), rounding the result to this currency's scale using the
     * given rounding mode. The rounding mode is explicit at the call site
     * because it is a business rule (see {@code FeePolicy}, {@code
     * FxConversion}), not an intrinsic property of {@link Money}.
     */
    public Money multiply(BigDecimal factor, RoundingMode roundingMode) {
        Objects.requireNonNull(factor, "factor");
        Objects.requireNonNull(roundingMode, "roundingMode");
        return new Money(amount.multiply(factor).setScale(currency.minorUnitScale(), roundingMode), currency);
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isGreaterThan(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) > 0;
    }

    public boolean isGreaterThanOrEqualTo(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) >= 0;
    }

    public boolean isLessThan(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) < 0;
    }

    public BigDecimal amount() {
        return amount;
    }

    public Currency currency() {
        return currency;
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other");
        if (this.currency != other.currency) {
            throw new CurrencyMismatchException(this.currency, other.currency);
        }
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Money money)) return false;
        // amount is always normalized to currency.minorUnitScale() by the factory
        // methods, so plain BigDecimal#equals (scale-sensitive) is safe here and
        // stays consistent with hashCode without needing compareTo semantics.
        return amount.equals(money.amount) && currency == money.currency;
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount, currency);
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency;
    }
}
