package com.mint.infrastructure.adapter.inmemory;

import com.mint.application.port.FxQuoteRepository;
import com.mint.domain.fx.FXQuote;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryFxQuoteRepository implements FxQuoteRepository {

    private final ConcurrentHashMap<UUID, FXQuote> quotes = new ConcurrentHashMap<>();
    private final Set<UUID> consumed = ConcurrentHashMap.newKeySet();

    @Override
    public void save(FXQuote quote) {
        quotes.put(quote.id(), quote);
    }

    @Override
    public Optional<FXQuote> findById(UUID id) {
        return Optional.ofNullable(quotes.get(id));
    }

    @Override
    public boolean markConsumed(UUID quoteId) {
        return consumed.add(quoteId);
    }
}
