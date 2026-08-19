package com.mint.infrastructure.web;

import com.mint.application.port.FxQuoteRepository;
import com.mint.application.service.FxQuoteNotFoundException;
import com.mint.domain.fx.FXQuote;
import com.mint.domain.fx.FXRate;
import com.mint.domain.fx.FxRateProvider;
import com.mint.domain.money.Money;
import com.mint.infrastructure.web.dto.CreateFxQuoteRequest;
import com.mint.infrastructure.web.dto.FxQuoteResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fx/quotes")
public class FxQuoteController {

    /** How long a quote stays valid once issued — matches the example in README.md#fx-engine. */
    private static final Duration QUOTE_VALIDITY = Duration.ofSeconds(30);

    private final FxQuoteRepository fxQuoteRepository;
    private final FxRateProvider fxRateProvider;
    private final Clock clock;

    public FxQuoteController(FxQuoteRepository fxQuoteRepository, FxRateProvider fxRateProvider, Clock clock) {
        this.fxQuoteRepository = fxQuoteRepository;
        this.fxRateProvider = fxRateProvider;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FxQuoteResponse create(@Valid @RequestBody CreateFxQuoteRequest request) {
        var now = clock.instant();
        FXRate rate = fxRateProvider.rateFor(request.baseCurrency(), request.quoteCurrency(), now);
        FXQuote quote = FXQuote.create(
                UUID.randomUUID(), rate, Money.of(request.baseAmount(), request.baseCurrency()), QUOTE_VALIDITY, now);
        fxQuoteRepository.save(quote);
        return FxQuoteResponse.from(quote);
    }

    @GetMapping("/{id}")
    public FxQuoteResponse getById(@PathVariable UUID id) {
        return FxQuoteResponse.from(fxQuoteRepository.findById(id).orElseThrow(() -> new FxQuoteNotFoundException(id)));
    }
}
