package com.mint.domain.ledger;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LedgerTransactionTest {

    private final UUID accountA = UUID.randomUUID();
    private final UUID accountB = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void balancedTwoEntryTransferConstructsSuccessfully() {
        UUID txId = UUID.randomUUID();
        LedgerTransaction tx = LedgerTransaction.of(
                txId,
                LedgerTransactionType.TRANSFER,
                "transfer-1",
                now,
                List.of(
                        new LedgerEntry(UUID.randomUUID(), txId, accountA, Money.of("-100.00", Currency.EUR), now),
                        new LedgerEntry(UUID.randomUUID(), txId, accountB, Money.of("100.00", Currency.EUR), now)));

        assertThat(tx.entries()).hasSize(2);
        Money sum = tx.entries().stream().map(LedgerEntry::amount).reduce(Money.zero(Currency.EUR), Money::add);
        assertThat(sum.isZero()).isTrue();
    }

    @Test
    void unbalancedTransactionCannotBeConstructed() {
        UUID txId = UUID.randomUUID();
        assertThatThrownBy(() -> LedgerTransaction.of(
                        txId,
                        LedgerTransactionType.TRANSFER,
                        "transfer-bad",
                        now,
                        List.of(
                                new LedgerEntry(UUID.randomUUID(), txId, accountA, Money.of("-100.00", Currency.EUR), now),
                                new LedgerEntry(UUID.randomUUID(), txId, accountB, Money.of("99.00", Currency.EUR), now))))
                .isInstanceOf(UnbalancedLedgerTransactionException.class)
                .hasMessageContaining("EUR");
    }

    @Test
    void eachCurrencyGroupMustBalanceIndependently() {
        // A cross-currency transfer must not net EUR against USD directly.
        UUID txId = UUID.randomUUID();
        UUID clearing = UUID.randomUUID();
        assertThatThrownBy(() -> LedgerTransaction.of(
                        txId,
                        LedgerTransactionType.TRANSFER,
                        "fx-bad",
                        now,
                        List.of(
                                new LedgerEntry(UUID.randomUUID(), txId, accountA, Money.of("-100.00", Currency.EUR), now),
                                new LedgerEntry(UUID.randomUUID(), txId, clearing, Money.of("108.00", Currency.USD), now))))
                .isInstanceOf(UnbalancedLedgerTransactionException.class);
    }

    @Test
    void balancedCrossCurrencyTransferUsesTwoCurrencyGroups() {
        UUID txId = UUID.randomUUID();
        UUID clearing = UUID.randomUUID();
        LedgerTransaction tx = LedgerTransaction.of(
                txId,
                LedgerTransactionType.TRANSFER,
                "fx-ok",
                now,
                List.of(
                        new LedgerEntry(UUID.randomUUID(), txId, accountA, Money.of("-100.00", Currency.EUR), now),
                        new LedgerEntry(UUID.randomUUID(), txId, clearing, Money.of("100.00", Currency.EUR), now),
                        new LedgerEntry(UUID.randomUUID(), txId, clearing, Money.of("-108.00", Currency.USD), now),
                        new LedgerEntry(UUID.randomUUID(), txId, accountB, Money.of("108.00", Currency.USD), now)));

        assertThat(tx.entries()).hasSize(4);
    }

    @Test
    void entryReferencingAnotherTransactionIsRejected() {
        UUID txId = UUID.randomUUID();
        UUID otherTxId = UUID.randomUUID();
        assertThatThrownBy(() -> LedgerTransaction.of(
                        txId,
                        LedgerTransactionType.TRANSFER,
                        "mismatched",
                        now,
                        List.of(new LedgerEntry(UUID.randomUUID(), otherTxId, accountA, Money.of("1.00", Currency.EUR), now))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void emptyEntriesRejected() {
        UUID txId = UUID.randomUUID();
        assertThatThrownBy(() -> LedgerTransaction.of(txId, LedgerTransactionType.TRANSFER, "empty", now, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reversalNegatesEveryEntryAndIsItselfBalanced() {
        UUID txId = UUID.randomUUID();
        LedgerTransaction original = LedgerTransaction.of(
                txId,
                LedgerTransactionType.TRANSFER,
                "transfer-2",
                now,
                List.of(
                        new LedgerEntry(UUID.randomUUID(), txId, accountA, Money.of("-50.00", Currency.EUR), now),
                        new LedgerEntry(UUID.randomUUID(), txId, accountB, Money.of("50.00", Currency.EUR), now)));

        UUID reversalId = UUID.randomUUID();
        Instant later = now.plusSeconds(60);
        LedgerTransaction reversal = original.reverse(
                reversalId, later, List.of(UUID.randomUUID(), UUID.randomUUID()));

        assertThat(reversal.type()).isEqualTo(LedgerTransactionType.REVERSAL);
        assertThat(reversal.reversalOfTransactionId()).isEqualTo(txId);
        assertThat(reversal.entries()).hasSize(2);
        assertThat(reversal.entries().get(0).amount()).isEqualTo(Money.of("50.00", Currency.EUR));
        assertThat(reversal.entries().get(1).amount()).isEqualTo(Money.of("-50.00", Currency.EUR));
    }

    @Test
    void reversalOfAReversalIsRejected() {
        UUID txId = UUID.randomUUID();
        LedgerTransaction original = LedgerTransaction.of(
                txId,
                LedgerTransactionType.TRANSFER,
                "transfer-3",
                now,
                List.of(
                        new LedgerEntry(UUID.randomUUID(), txId, accountA, Money.of("-10.00", Currency.EUR), now),
                        new LedgerEntry(UUID.randomUUID(), txId, accountB, Money.of("10.00", Currency.EUR), now)));
        LedgerTransaction reversal =
                original.reverse(UUID.randomUUID(), now, List.of(UUID.randomUUID(), UUID.randomUUID()));

        assertThatThrownBy(() -> reversal.reverse(UUID.randomUUID(), now, List.of(UUID.randomUUID(), UUID.randomUUID())))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void zeroAmountEntryIsRejected() {
        UUID txId = UUID.randomUUID();
        assertThatThrownBy(() -> new LedgerEntry(UUID.randomUUID(), txId, accountA, Money.zero(Currency.EUR), now))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
