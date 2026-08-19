package com.mint.domain.fee;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * One currency's fee formula: {@code fixedComponent + (amount * percentageRate)},
 * floored at {@code minimumFee}. All three parts are configurable per
 * currency so e.g. a currency with a much larger unit magnitude (HUF, JPY)
 * can have a proportionally different minimum than EUR.
 *
 * <p>The percentage component rounds with {@link RoundingMode#HALF_EVEN} —
 * the same default every other monetary computation in MINT uses (see
 * {@code Money}'s class Javadoc) — deliberately, so the fee engine doesn't
 * introduce a special "rounds in the platform's favor" rule that would need
 * separate justification.
 */
public record FeeRule(Currency currency, Money fixedComponent, BigDecimal percentageRate, Money minimumFee) {

    public FeeRule {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(fixedComponent, "fixedComponent");
        Objects.requireNonNull(percentageRate, "percentageRate");
        Objects.requireNonNull(minimumFee, "minimumFee");
        if (fixedComponent.currency() != currency || minimumFee.currency() != currency) {
            throw new IllegalArgumentException("fixedComponent and minimumFee must be in " + currency);
        }
        if (fixedComponent.isNegative() || minimumFee.isNegative()) {
            throw new IllegalArgumentException("fixedComponent and minimumFee must not be negative");
        }
        if (percentageRate.signum() < 0) {
            throw new IllegalArgumentException("percentageRate must not be negative");
        }
    }

    public Money apply(Money amount) {
        if (amount.currency() != currency) {
            throw new IllegalArgumentException("Amount currency %s does not match fee rule currency %s"
                    .formatted(amount.currency(), currency));
        }
        Money percentagePart = amount.multiply(percentageRate, RoundingMode.HALF_EVEN);
        Money computedFee = fixedComponent.add(percentagePart);
        return computedFee.isGreaterThan(minimumFee) ? computedFee : minimumFee;
    }
}
