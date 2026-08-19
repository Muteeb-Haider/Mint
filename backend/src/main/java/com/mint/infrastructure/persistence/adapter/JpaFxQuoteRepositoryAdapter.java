package com.mint.infrastructure.persistence.adapter;

import com.mint.application.port.FxQuoteRepository;
import com.mint.domain.fx.FXQuote;
import com.mint.domain.fx.FXRate;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.infrastructure.persistence.jpa.FxQuoteEntity;
import com.mint.infrastructure.persistence.jpa.FxQuoteJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaFxQuoteRepositoryAdapter implements FxQuoteRepository {

    private final FxQuoteJpaRepository jpaRepository;

    public JpaFxQuoteRepositoryAdapter(FxQuoteJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public void save(FXQuote quote) {
        jpaRepository.save(new FxQuoteEntity(
                quote.id(),
                quote.baseCurrency().name(),
                quote.quoteCurrency().name(),
                quote.baseAmount().amount(),
                quote.rate(),
                quote.quotedAmount().amount(),
                quote.createdAt(),
                quote.expiresAt(),
                false));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FXQuote> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional
    public boolean markConsumed(UUID quoteId) {
        return jpaRepository.markConsumedIfNotAlready(quoteId) > 0;
    }

    private FXQuote toDomain(FxQuoteEntity e) {
        Currency base = Currency.valueOf(e.getBaseCurrency());
        Currency quote = Currency.valueOf(e.getQuoteCurrency());
        // Reconstruct via FXQuote.create with a synthetic FXRate carrying the
        // stored rate as both bid and ask: the quote itself only ever needed
        // the single rate it was priced at (the ask side — see FXQuote's
        // Javadoc), and that's exactly what's persisted.
        FXRate storedRate = new FXRate(base, quote, e.getRate(), e.getRate(), e.getRate(), e.getCreatedAt());
        Duration validity = Duration.between(e.getCreatedAt(), e.getExpiresAt());
        return FXQuote.create(e.getId(), storedRate, Money.of(e.getBaseAmount(), base), validity, e.getCreatedAt());
    }
}
