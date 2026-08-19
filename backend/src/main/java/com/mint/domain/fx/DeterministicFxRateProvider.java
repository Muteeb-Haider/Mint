package com.mint.domain.fx;

import com.mint.domain.money.Currency;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Generates synthetic FX rates. These are explicitly <strong>not</strong>
 * real market data — MINT is a simulator, and using a live feed would
 * require licensing, introduce non-determinism into tests, and imply a
 * trading-accuracy guarantee this project makes no claim to.
 *
 * <p>Rates are built in three deterministic steps, keyed off {@code
 * (base, quote, asOf)} so the same inputs always produce the same rate
 * (needed for reproducible tests and for quote/execution consistency
 * checks):
 *
 * <ol>
 *   <li><b>Triangulation.</b> Every currency has a fixed EUR-anchored base
 *       rate ({@link #EUR_ANCHORED_RATE}, "how many units of X equal 1
 *       EUR"). Any base/quote mid rate is derived as
 *       {@code EUR_ANCHORED_RATE(quote) / EUR_ANCHORED_RATE(base)} — the
 *       standard way a rates desk avoids maintaining an inconsistent
 *       independent rate for every one of the ~30 pairs six currencies
 *       produce.</li>
 *   <li><b>Deterministic drift.</b> A small, seeded pseudo-random
 *       adjustment (±10 basis points) derived from hashing {@code (base,
 *       quote, asOf truncated to the minute)} is applied to the mid rate,
 *       so rates visibly move over time without being either constant or
 *       genuinely random. {@link Random} is seeded explicitly — this is
 *       simulation noise, not a security- or money-affecting computation,
 *       so a seeded PRNG is an intentional, documented choice, not an
 *       oversight.</li>
 *   <li><b>Spread.</b> A fixed {@link #HALF_SPREAD} is applied around the
 *       drifted mid to produce bid (mid − spread) and ask (mid + spread),
 *       modeling the margin a real market maker would charge.</li>
 * </ol>
 */
public final class DeterministicFxRateProvider implements FxRateProvider {

    /** How many units of each currency are worth 1 EUR. Order of magnitude only, not sourced from any market. */
    private static final Map<Currency, BigDecimal> EUR_ANCHORED_RATE = buildAnchors();

    private static final int RATE_SCALE = 6;
    private static final BigDecimal HALF_SPREAD = new BigDecimal("0.0025"); // 25 bps each side, 50 bps total
    private static final int MAX_DRIFT_BASIS_POINTS = 10;

    private static Map<Currency, BigDecimal> buildAnchors() {
        Map<Currency, BigDecimal> anchors = new EnumMap<>(Currency.class);
        anchors.put(Currency.EUR, BigDecimal.ONE);
        anchors.put(Currency.USD, new BigDecimal("1.08"));
        anchors.put(Currency.GBP, new BigDecimal("0.86"));
        anchors.put(Currency.HUF, new BigDecimal("395.00"));
        anchors.put(Currency.CHF, new BigDecimal("0.95"));
        anchors.put(Currency.JPY, new BigDecimal("163.00"));
        return Map.copyOf(anchors);
    }

    @Override
    public FXRate rateFor(Currency base, Currency quote, Instant asOf) {
        if (base == quote) {
            throw new IllegalArgumentException("base and quote currency must differ");
        }
        BigDecimal baseAnchor = EUR_ANCHORED_RATE.get(base);
        BigDecimal quoteAnchor = EUR_ANCHORED_RATE.get(quote);
        BigDecimal triangulatedMid = quoteAnchor.divide(baseAnchor, new MathContext(12));

        BigDecimal drifted = triangulatedMid.multiply(driftFactor(base, quote, asOf));
        BigDecimal mid = drifted.setScale(RATE_SCALE, RoundingMode.HALF_EVEN);

        BigDecimal spread = mid.multiply(HALF_SPREAD).setScale(RATE_SCALE, RoundingMode.HALF_EVEN);
        BigDecimal bid = mid.subtract(spread);
        BigDecimal ask = mid.add(spread);

        return new FXRate(base, quote, mid, bid, ask, asOf);
    }

    private BigDecimal driftFactor(Currency base, Currency quote, Instant asOf) {
        long minuteBucket = asOf.getEpochSecond() / 60;
        long seed = 31L * (31L * base.hashCode() + quote.hashCode()) + minuteBucket;
        Random random = new Random(seed);
        int driftBasisPoints = random.nextInt(2 * MAX_DRIFT_BASIS_POINTS + 1) - MAX_DRIFT_BASIS_POINTS;
        return BigDecimal.ONE.add(BigDecimal.valueOf(driftBasisPoints, 4));
    }
}
