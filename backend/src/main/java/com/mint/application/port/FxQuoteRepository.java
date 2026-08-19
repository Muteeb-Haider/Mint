package com.mint.application.port;

import com.mint.domain.fx.FXQuote;

import java.util.Optional;
import java.util.UUID;

public interface FxQuoteRepository {

    void save(FXQuote quote);

    Optional<FXQuote> findById(UUID id);

    /**
     * Atomically marks a quote as consumed. Returns {@code true} the first
     * time this is called for a given quote id, {@code false} on every
     * subsequent call — preventing the same quote from being spent by two
     * transfers.
     */
    boolean markConsumed(UUID quoteId);
}
