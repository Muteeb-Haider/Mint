package com.mint.domain.fx;

import com.mint.domain.money.Currency;

import java.time.Instant;

/** Source of exchange rates. MINT ships exactly one implementation, {@link DeterministicFxRateProvider}. */
public interface FxRateProvider {

    FXRate rateFor(Currency base, Currency quote, Instant asOf);
}
