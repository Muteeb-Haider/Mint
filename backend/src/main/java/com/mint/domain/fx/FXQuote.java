package com.mint.domain.fx;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A time-bound offer to convert {@code baseAmount} into {@code
 * quotedAmount} at a locked-in rate. MINT applies the {@link FXRate#ask()}
 * side — the rate at which the system sells the quote currency — since a
 * transfer is always the customer buying the destination currency from the
 * system.
 *
 * <p>Quotes are immutable and single-purpose: once {@code expiresAt}
 * passes, {@link #requireNotExpired} throws rather than letting a caller
 * fall back to a fresh rate under the same quote id. Whether a still-valid
 * quote has already been spent on another transfer is tracked by the
 * application layer (see {@code application.port.FxQuoteRepository}), not
 * here — that's bookkeeping about usage, not a property of the quote
 * itself.
 */
public final class FXQuote {

    private final UUID id;
    private final Currency baseCurrency;
    private final Currency quoteCurrency;
    private final Money baseAmount;
    private final java.math.BigDecimal rate;
    private final Money quotedAmount;
    private final Instant createdAt;
    private final Instant expiresAt;

    private FXQuote(
            UUID id,
            Currency baseCurrency,
            Currency quoteCurrency,
            Money baseAmount,
            java.math.BigDecimal rate,
            Money quotedAmount,
            Instant createdAt,
            Instant expiresAt) {
        this.id = id;
        this.baseCurrency = baseCurrency;
        this.quoteCurrency = quoteCurrency;
        this.baseAmount = baseAmount;
        this.rate = rate;
        this.quotedAmount = quotedAmount;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public static FXQuote create(UUID id, FXRate rate, Money baseAmount, Duration validity, Instant now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(rate, "rate");
        Objects.requireNonNull(baseAmount, "baseAmount");
        Objects.requireNonNull(validity, "validity");
        Objects.requireNonNull(now, "now");
        if (rate.base() != baseAmount.currency()) {
            throw new IllegalArgumentException(
                    "Rate base %s does not match amount currency %s".formatted(rate.base(), baseAmount.currency()));
        }
        if (!baseAmount.isPositive()) {
            throw new IllegalArgumentException("baseAmount must be positive");
        }
        if (validity.isNegative() || validity.isZero()) {
            throw new IllegalArgumentException("validity must be positive");
        }
        Money quotedAmount = FxConversion.convert(baseAmount, rate.ask(), rate.quote());
        return new FXQuote(id, rate.base(), rate.quote(), baseAmount, rate.ask(), quotedAmount, now, now.plus(validity));
    }

    public void requireNotExpired(Instant now) {
        if (now.isAfter(expiresAt)) {
            throw new QuoteExpiredException(id, expiresAt);
        }
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }

    public UUID id() {
        return id;
    }

    public Currency baseCurrency() {
        return baseCurrency;
    }

    public Currency quoteCurrency() {
        return quoteCurrency;
    }

    public Money baseAmount() {
        return baseAmount;
    }

    public java.math.BigDecimal rate() {
        return rate;
    }

    public Money quotedAmount() {
        return quotedAmount;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }
}
