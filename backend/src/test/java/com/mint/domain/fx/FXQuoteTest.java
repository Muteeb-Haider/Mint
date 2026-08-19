package com.mint.domain.fx;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FXQuoteTest {

    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void quoteConvertsBaseAmountUsingTheAskRate() {
        FXRate rate = new FXRate(
                Currency.EUR, Currency.USD, new BigDecimal("1.100000"), new BigDecimal("1.099000"), new BigDecimal("1.101000"), now);

        FXQuote quote = FXQuote.create(UUID.randomUUID(), rate, Money.of("500.00", Currency.EUR), Duration.ofSeconds(30), now);

        assertThat(quote.rate()).isEqualByComparingTo("1.101000");
        assertThat(quote.quotedAmount()).isEqualTo(Money.of("550.50", Currency.USD));
    }

    @Test
    void quoteExpiresAfterTheGivenValidityWindow() {
        FXRate rate = new FXRate(
                Currency.EUR, Currency.USD, new BigDecimal("1.100000"), new BigDecimal("1.099000"), new BigDecimal("1.101000"), now);
        FXQuote quote = FXQuote.create(UUID.randomUUID(), rate, Money.of("500.00", Currency.EUR), Duration.ofSeconds(30), now);

        assertThat(quote.isExpired(now.plusSeconds(29))).isFalse();
        assertThat(quote.isExpired(now.plusSeconds(31))).isTrue();
    }

    @Test
    void executingAnExpiredQuoteThrowsExplicitlyRatherThanReprice() {
        FXRate rate = new FXRate(
                Currency.EUR, Currency.USD, new BigDecimal("1.100000"), new BigDecimal("1.099000"), new BigDecimal("1.101000"), now);
        FXQuote quote = FXQuote.create(UUID.randomUUID(), rate, Money.of("500.00", Currency.EUR), Duration.ofSeconds(30), now);

        assertThatThrownBy(() -> quote.requireNotExpired(now.plusSeconds(31))).isInstanceOf(QuoteExpiredException.class);
    }

    @Test
    void quoteRateMustMatchBaseAmountCurrency() {
        FXRate rate = new FXRate(
                Currency.EUR, Currency.USD, new BigDecimal("1.100000"), new BigDecimal("1.099000"), new BigDecimal("1.101000"), now);

        assertThatThrownBy(() -> FXQuote.create(
                        UUID.randomUUID(), rate, Money.of("500.00", Currency.USD), Duration.ofSeconds(30), now))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
