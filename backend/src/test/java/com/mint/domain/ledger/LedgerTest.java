package com.mint.domain.ledger;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class LedgerTest {

    @Test
    void balanceIsDerivedBySummingAnAccountsEntries() {
        Ledger ledger = new Ledger();
        UUID accountA = UUID.randomUUID();
        UUID accountB = UUID.randomUUID();
        Instant now = Instant.parse("2026-08-19T12:00:00Z");

        record(ledger, accountA, accountB, "100.00", now);
        record(ledger, accountA, accountB, "25.00", now.plusSeconds(1));

        assertThat(ledger.balanceOf(accountA, Currency.EUR)).isEqualTo(Money.of("-125.00", Currency.EUR));
        assertThat(ledger.balanceOf(accountB, Currency.EUR)).isEqualTo(Money.of("125.00", Currency.EUR));
    }

    @Test
    void totalAcrossAllAccountsIsAlwaysZero() {
        Ledger ledger = new Ledger();
        UUID accountA = UUID.randomUUID();
        UUID accountB = UUID.randomUUID();
        UUID accountC = UUID.randomUUID();
        Instant now = Instant.parse("2026-08-19T12:00:00Z");

        record(ledger, accountA, accountB, "100.00", now);
        record(ledger, accountB, accountC, "40.00", now.plusSeconds(1));
        record(ledger, accountC, accountA, "10.00", now.plusSeconds(2));

        assertThat(ledger.totalAcrossAllAccounts(Currency.EUR)).isEqualTo(Money.zero(Currency.EUR));
    }

    @Test
    void reversalRestoresPreReversalBalances() {
        Ledger ledger = new Ledger();
        UUID accountA = UUID.randomUUID();
        UUID accountB = UUID.randomUUID();
        Instant now = Instant.parse("2026-08-19T12:00:00Z");

        LedgerTransaction original = record(ledger, accountA, accountB, "75.00", now);
        LedgerTransaction reversal = original.reverse(
                UUID.randomUUID(), now.plusSeconds(5), List.of(UUID.randomUUID(), UUID.randomUUID()));
        ledger.record(reversal);

        assertThat(ledger.balanceOf(accountA, Currency.EUR)).isEqualTo(Money.zero(Currency.EUR));
        assertThat(ledger.balanceOf(accountB, Currency.EUR)).isEqualTo(Money.zero(Currency.EUR));
        assertThat(ledger.totalAcrossAllAccounts(Currency.EUR)).isEqualTo(Money.zero(Currency.EUR));
    }

    private LedgerTransaction record(Ledger ledger, UUID from, UUID to, String amount, Instant at) {
        UUID txId = UUID.randomUUID();
        LedgerTransaction tx = LedgerTransaction.of(
                txId,
                LedgerTransactionType.TRANSFER,
                "t-" + txId,
                at,
                List.of(
                        new LedgerEntry(UUID.randomUUID(), txId, from, Money.of(amount, Currency.EUR).negate(), at),
                        new LedgerEntry(UUID.randomUUID(), txId, to, Money.of(amount, Currency.EUR), at)));
        ledger.record(tx);
        return tx;
    }
}
