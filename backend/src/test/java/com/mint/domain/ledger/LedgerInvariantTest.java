package com.mint.domain.ledger;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Money-conservation invariant suite: run through {@code ./gradlew
 * invariantTest}. Generates a large number of synthetic, randomly-sized
 * transfers between a pool of accounts (including chains, self-loops
 * skipped, and reversals) and checks that after all of them:
 *
 * <ol>
 *   <li>the ledger-wide total in the currency is exactly zero;</li>
 *   <li>the sum of every individual account balance equals zero;</li>
 *   <li>every transaction recorded is internally balanced (re-verified by
 *       independently re-summing its entries, not just trusting
 *       construction-time validation).</li>
 * </ol>
 *
 * <p>The transfer count is intentionally large enough to be a meaningful
 * stress check while keeping the suite fast (pure in-memory arithmetic, no
 * I/O). Output below reports the real, measured count from this run.
 */
@Tag("invariant")
class LedgerInvariantTest {

    private static final int ACCOUNT_POOL_SIZE = 50;
    private static final int TRANSFER_COUNT = 100_000;

    @Test
    void moneyIsConservedAcrossManySyntheticTransfers() {
        Ledger ledger = new Ledger();
        UUID[] accounts = new UUID[ACCOUNT_POOL_SIZE];
        for (int i = 0; i < accounts.length; i++) {
            accounts[i] = UUID.randomUUID();
        }

        Random random = new Random(42); // fixed seed: deterministic, reproducible failures
        Instant clock = Instant.parse("2026-01-01T00:00:00Z");
        int reversalCount = 0;

        for (int i = 0; i < TRANSFER_COUNT; i++) {
            int fromIdx = random.nextInt(accounts.length);
            int toIdx;
            do {
                toIdx = random.nextInt(accounts.length);
            } while (toIdx == fromIdx);

            BigDecimal rawAmount = BigDecimal.valueOf(1 + random.nextInt(100_000), 2); // up to 1000.00
            Money amount = Money.of(rawAmount.setScale(2, RoundingMode.HALF_EVEN), Currency.EUR);
            clock = clock.plusSeconds(1);

            UUID txId = UUID.randomUUID();
            LedgerTransaction tx = LedgerTransaction.of(
                    txId,
                    LedgerTransactionType.TRANSFER,
                    "synthetic-" + i,
                    clock,
                    List.of(
                            new LedgerEntry(UUID.randomUUID(), txId, accounts[fromIdx], amount.negate(), clock),
                            new LedgerEntry(UUID.randomUUID(), txId, accounts[toIdx], amount, clock)));
            ledger.record(tx);

            // Every 10th transfer, immediately reverse it, exercising the
            // reversal path within the same synthetic run.
            if (i % 10 == 0) {
                LedgerTransaction reversal =
                        tx.reverse(UUID.randomUUID(), clock.plusMillis(1), List.of(UUID.randomUUID(), UUID.randomUUID()));
                ledger.record(reversal);
                reversalCount++;
            }
        }

        // Invariant 1: every recorded transaction independently re-verified as balanced.
        for (LedgerTransaction tx : ledger.transactions()) {
            Money sum = tx.entries().stream()
                    .map(LedgerEntry::amount)
                    .reduce(Money.zero(Currency.EUR), Money::add);
            assertThat(sum.isZero())
                    .as("transaction %s must independently re-sum to zero", tx.id())
                    .isTrue();
        }

        // Invariant 2: ledger-wide total is exactly zero (money neither created nor destroyed).
        Money total = ledger.totalAcrossAllAccounts(Currency.EUR);
        assertThat(total).as("total money across all accounts").isEqualTo(Money.zero(Currency.EUR));

        // Invariant 3: sum of every individual account's derived balance is also zero.
        Money sumOfBalances = Money.zero(Currency.EUR);
        for (UUID account : accounts) {
            sumOfBalances = sumOfBalances.add(ledger.balanceOf(account, Currency.EUR));
        }
        assertThat(sumOfBalances).as("sum of per-account balances").isEqualTo(Money.zero(Currency.EUR));

        System.out.printf(
                "[invariantTest] synthetic transfers=%d reversals=%d ledger_transactions=%d accounts=%d "
                        + "final_total=%s sum_of_balances=%s%n",
                TRANSFER_COUNT,
                reversalCount,
                ledger.transactionCount(),
                ACCOUNT_POOL_SIZE,
                total.amount().toPlainString(),
                sumOfBalances.amount().toPlainString());
    }
}
