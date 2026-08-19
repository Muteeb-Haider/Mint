package com.mint.domain.transfer;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransferTest {

    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");
    private final UUID sender = UUID.randomUUID();
    private final UUID receiver = UUID.randomUUID();

    @Test
    void sameCurrencyTransferCreatesInCreatedState() {
        Transfer transfer = Transfer.create(
                UUID.randomUUID(),
                "idem-1",
                sender,
                receiver,
                Money.of("100.00", Currency.EUR),
                Money.of("2.50", Currency.EUR),
                null,
                Money.of("100.00", Currency.EUR),
                now);

        assertThat(transfer.status()).isEqualTo(TransferStatus.CREATED);
        assertThat(transfer.totalDebit()).isEqualTo(Money.of("102.50", Currency.EUR));
    }

    @Test
    void crossCurrencyTransferRequiresAnFxQuote() {
        assertThatThrownBy(() -> Transfer.create(
                        UUID.randomUUID(),
                        "idem-2",
                        sender,
                        receiver,
                        Money.of("100.00", Currency.EUR),
                        Money.of("2.50", Currency.EUR),
                        null,
                        Money.of("108.00", Currency.USD),
                        now))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sameCurrencyTransferMustNotReferenceAnFxQuote() {
        assertThatThrownBy(() -> Transfer.create(
                        UUID.randomUUID(),
                        "idem-3",
                        sender,
                        receiver,
                        Money.of("100.00", Currency.EUR),
                        Money.of("2.50", Currency.EUR),
                        UUID.randomUUID(),
                        Money.of("100.00", Currency.EUR),
                        now))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cannotTransferToSelf() {
        assertThatThrownBy(() -> Transfer.create(
                        UUID.randomUUID(),
                        "idem-4",
                        sender,
                        sender,
                        Money.of("10.00", Currency.EUR),
                        Money.zero(Currency.EUR),
                        null,
                        Money.of("10.00", Currency.EUR),
                        now))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void followsLifecycleThroughToCompletion() {
        Transfer transfer = createValidTransfer();

        Transfer completed = transfer
                .transitionTo(TransferStatus.VALIDATING, now.plusSeconds(1))
                .transitionTo(TransferStatus.RISK_CHECK, now.plusSeconds(2))
                .transitionTo(TransferStatus.PROCESSING, now.plusSeconds(3))
                .transitionTo(TransferStatus.COMPLETED, now.plusSeconds(4));

        assertThat(completed.status()).isEqualTo(TransferStatus.COMPLETED);
        assertThat(completed.updatedAt()).isEqualTo(now.plusSeconds(4));
        // Original instance is untouched by each transition.
        assertThat(transfer.status()).isEqualTo(TransferStatus.CREATED);
    }

    @Test
    void illegalTransitionThrowsAndLeavesStateUnchanged() {
        Transfer transfer = createValidTransfer();

        assertThatThrownBy(() -> transfer.transitionTo(TransferStatus.COMPLETED, now.plusSeconds(1)))
                .isInstanceOf(InvalidTransferStateTransitionException.class);
        assertThat(transfer.status()).isEqualTo(TransferStatus.CREATED);
    }

    @Test
    void failCapturesAReasonAndClearsOnFurtherTransitions() {
        Transfer failed = createValidTransfer()
                .transitionTo(TransferStatus.VALIDATING, now.plusSeconds(1))
                .fail("account frozen", now.plusSeconds(2));

        assertThat(failed.status()).isEqualTo(TransferStatus.FAILED);
        assertThat(failed.failureReason()).contains("account frozen");

        Transfer reversed = failed.transitionTo(TransferStatus.REVERSED, now.plusSeconds(3));
        assertThat(reversed.failureReason()).isEmpty();
    }

    private Transfer createValidTransfer() {
        return Transfer.create(
                UUID.randomUUID(),
                "idem-5",
                sender,
                receiver,
                Money.of("100.00", Currency.EUR),
                Money.of("2.50", Currency.EUR),
                null,
                Money.of("100.00", Currency.EUR),
                now);
    }
}
