package com.mint.application.service;

import com.mint.domain.account.Account;
import com.mint.domain.fx.FXQuote;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.domain.transfer.Transfer;
import com.mint.domain.transfer.TransferStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CreateTransferServiceTest {

    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void sameCurrencyTransferCompletesAndMovesTheCorrectAmounts() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "1000.00");
        Account receiver = fx.openCustomer(Currency.EUR);

        Transfer transfer = fx.createTransferService.execute(
                new CreateTransferCommand("key-1", sender.id(), receiver.id(), Money.of("100.00", Currency.EUR), null));

        assertThat(transfer.status()).isEqualTo(TransferStatus.COMPLETED);
        assertThat(transfer.feeAmount()).isEqualTo(Money.of("1.00", Currency.EUR)); // 0.5% of 100, floored at 1.00 minimum

        assertThat(fx.accountRepository.findById(sender.id()).orElseThrow().balance())
                .isEqualTo(Money.of("899.00", Currency.EUR)); // 1000 - 100 - 1 fee
        assertThat(fx.accountRepository.findById(receiver.id()).orElseThrow().balance())
                .isEqualTo(Money.of("100.00", Currency.EUR));
    }

    @Test
    void crossCurrencyTransferConsumesTheQuoteAndConvertsAtItsRate() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "1000.00");
        Account receiver = fx.openCustomer(Currency.USD);
        FXQuote quote = fx.quoteFor(Currency.EUR, Currency.USD, Money.of("100.00", Currency.EUR), Duration.ofSeconds(30));

        Transfer transfer = fx.createTransferService.execute(
                new CreateTransferCommand("key-2", sender.id(), receiver.id(), Money.of("100.00", Currency.EUR), quote.id()));

        assertThat(transfer.status()).isEqualTo(TransferStatus.COMPLETED);
        assertThat(transfer.receiveAmount()).isEqualTo(quote.quotedAmount());
        assertThat(fx.accountRepository.findById(receiver.id()).orElseThrow().balance()).isEqualTo(quote.quotedAmount());
    }

    @Test
    void reusingAConsumedQuoteFailsTheSecondTransfer() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "1000.00");
        Account receiverA = fx.openCustomer(Currency.USD);
        Account receiverB = fx.openCustomer(Currency.USD);
        FXQuote quote = fx.quoteFor(Currency.EUR, Currency.USD, Money.of("50.00", Currency.EUR), Duration.ofSeconds(30));

        Transfer first = fx.createTransferService.execute(
                new CreateTransferCommand("key-3a", sender.id(), receiverA.id(), Money.of("50.00", Currency.EUR), quote.id()));
        assertThat(first.status()).isEqualTo(TransferStatus.COMPLETED);

        Transfer second = fx.createTransferService.execute(
                new CreateTransferCommand("key-3b", sender.id(), receiverB.id(), Money.of("50.00", Currency.EUR), quote.id()));
        assertThat(second.status()).isEqualTo(TransferStatus.FAILED);
        assertThat(second.failureReason().orElseThrow()).contains("already used");
    }

    @Test
    void expiredQuoteFailsTheTransferRatherThanSilentlyRepricing() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "1000.00");
        Account receiver = fx.openCustomer(Currency.USD);
        FXQuote quote = fx.quoteFor(Currency.EUR, Currency.USD, Money.of("50.00", Currency.EUR), Duration.ofSeconds(30));

        fx.clock.advance(Duration.ofSeconds(31));

        Transfer transfer = fx.createTransferService.execute(
                new CreateTransferCommand("key-4", sender.id(), receiver.id(), Money.of("50.00", Currency.EUR), quote.id()));

        assertThat(transfer.status()).isEqualTo(TransferStatus.FAILED);
        assertThat(transfer.failureReason().orElseThrow()).contains("expired");
    }

    @Test
    void insufficientFundsFailsTheTransferAsABusinessOutcomeNotAThrownException() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "10.00");
        Account receiver = fx.openCustomer(Currency.EUR);

        Transfer transfer = fx.createTransferService.execute(
                new CreateTransferCommand("key-5", sender.id(), receiver.id(), Money.of("100.00", Currency.EUR), null));

        assertThat(transfer.status()).isEqualTo(TransferStatus.FAILED);
        assertThat(fx.accountRepository.findById(sender.id()).orElseThrow().balance()).isEqualTo(Money.of("10.00", Currency.EUR));
    }

    @Test
    void unusuallyLargeTransferToANewBeneficiaryStopsAtRequiresReviewAndCanBeApproved() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "50000.00");
        Account receiver = fx.openCustomer(Currency.EUR);

        Transfer transfer = fx.createTransferService.execute(
                new CreateTransferCommand("key-6", sender.id(), receiver.id(), Money.of("15000.00", Currency.EUR), null));

        assertThat(transfer.status()).isEqualTo(TransferStatus.REQUIRES_REVIEW);
        assertThat(fx.accountRepository.findById(sender.id()).orElseThrow().balance())
                .as("no funds move while a transfer is under review")
                .isEqualTo(Money.of("50000.00", Currency.EUR));

        Transfer approved = fx.transferReviewService.approve(transfer.id());

        assertThat(approved.status()).isEqualTo(TransferStatus.COMPLETED);
        assertThat(fx.accountRepository.findById(receiver.id()).orElseThrow().balance())
                .isEqualTo(Money.of("15000.00", Currency.EUR));
    }

    @Test
    void reviewerCanRejectAFlaggedTransfer() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "50000.00");
        Account receiver = fx.openCustomer(Currency.EUR);

        Transfer transfer = fx.createTransferService.execute(
                new CreateTransferCommand("key-7", sender.id(), receiver.id(), Money.of("15000.00", Currency.EUR), null));

        Transfer rejected = fx.transferReviewService.reject(transfer.id(), "manual fraud review failed");

        assertThat(rejected.status()).isEqualTo(TransferStatus.FAILED);
        assertThat(rejected.failureReason()).contains("manual fraud review failed");
        assertThat(fx.accountRepository.findById(sender.id()).orElseThrow().balance())
                .isEqualTo(Money.of("50000.00", Currency.EUR));
    }

    @Test
    void sequentialDuplicateRequestReturnsTheOriginalTransferWithoutDoubleDebiting() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "1000.00");
        Account receiver = fx.openCustomer(Currency.EUR);
        CreateTransferCommand command =
                new CreateTransferCommand("key-8", sender.id(), receiver.id(), Money.of("100.00", Currency.EUR), null);

        Transfer first = fx.createTransferService.execute(command);
        Transfer duplicate = fx.createTransferService.execute(command);

        assertThat(duplicate.id()).isEqualTo(first.id());
        assertThat(fx.accountRepository.findById(sender.id()).orElseThrow().balance())
                .isEqualTo(Money.of("899.00", Currency.EUR)); // debited exactly once
    }

    @Test
    void reusingAnIdempotencyKeyWithADifferentBodyIsRejected() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "1000.00");
        Account receiverA = fx.openCustomer(Currency.EUR);
        Account receiverB = fx.openCustomer(Currency.EUR);

        fx.createTransferService.execute(
                new CreateTransferCommand("key-9", sender.id(), receiverA.id(), Money.of("50.00", Currency.EUR), null));

        assertThatThrownBy(() -> fx.createTransferService.execute(
                        new CreateTransferCommand("key-9", sender.id(), receiverB.id(), Money.of("50.00", Currency.EUR), null)))
                .isInstanceOf(com.mint.domain.idempotency.IdempotencyKeyConflictException.class);
    }

    @Test
    void retryAfterAnOperationalFailureSucceedsAsAFreshAttempt() {
        TransferFixture fx = new TransferFixture(now);
        Account receiver = fx.openCustomer(Currency.EUR);
        UUID bogusSenderId = UUID.randomUUID(); // triggers AccountNotFoundException: an operational failure
        String key = "key-10";

        assertThatThrownBy(() -> fx.createTransferService.execute(
                        new CreateTransferCommand(key, bogusSenderId, receiver.id(), Money.of("10.00", Currency.EUR), null)))
                .isInstanceOf(AccountNotFoundException.class);

        Account realSender = fx.openAndFundCustomer(Currency.EUR, "100.00");
        // Same idempotency key, now pointed at a real sender — must be treated as a fresh attempt.
        Transfer retried = fx.createTransferService.execute(
                new CreateTransferCommand(key, realSender.id(), receiver.id(), Money.of("10.00", Currency.EUR), null));

        assertThat(retried.status()).isEqualTo(TransferStatus.COMPLETED);
    }

    @Test
    void cannotTransferBetweenTwoAccountsInDifferentCurrenciesWithoutAQuote() {
        TransferFixture fx = new TransferFixture(now);
        Account sender = fx.openAndFundCustomer(Currency.EUR, "1000.00");
        Account receiver = fx.openCustomer(Currency.USD);

        assertThatThrownBy(() -> fx.createTransferService.execute(
                        new CreateTransferCommand("key-11", sender.id(), receiver.id(), Money.of("10.00", Currency.EUR), null)))
                .isInstanceOf(FxQuoteRequiredException.class);
    }
}
