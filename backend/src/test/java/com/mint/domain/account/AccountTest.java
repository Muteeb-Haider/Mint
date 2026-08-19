package com.mint.domain.account;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountTest {

    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void newCustomerAccountOpensAtZeroBalanceAndVersionZero() {
        Account account = Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, now);

        assertThat(account.balance()).isEqualTo(Money.zero(Currency.EUR));
        assertThat(account.version()).isZero();
        assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void customerAccountRequiresAnOwner() {
        assertThatThrownBy(() -> Account.open(UUID.randomUUID(), null, AccountType.CUSTOMER, Currency.EUR, now))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void systemAccountMustNotHaveAnOwner() {
        assertThatThrownBy(() -> Account.open(
                        UUID.randomUUID(), UUID.randomUUID(), AccountType.SYSTEM_FX_CLEARING, Currency.EUR, now))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void applyingACreditIncreasesBalanceAndVersion() {
        Account account = Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, now);

        Account updated = account.applyEntry(Money.of("50.00", Currency.EUR));

        assertThat(updated.balance()).isEqualTo(Money.of("50.00", Currency.EUR));
        assertThat(updated.version()).isEqualTo(1L);
    }

    @Test
    void customerAccountCannotGoNegative() {
        Account account = Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, now);

        assertThatThrownBy(() -> account.applyEntry(Money.of("-10.00", Currency.EUR)))
                .isInstanceOf(InsufficientFundsException.class);
    }

    @Test
    void systemFxClearingAccountMayGoNegative() {
        Account clearing = Account.open(UUID.randomUUID(), null, AccountType.SYSTEM_FX_CLEARING, Currency.USD, now);

        Account updated = clearing.applyEntry(Money.of("-500.00", Currency.USD));

        assertThat(updated.balance()).isEqualTo(Money.of("-500.00", Currency.USD));
    }

    @Test
    void frozenAccountRejectsEntries() {
        Account account = Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, now)
                .freeze();

        assertThatThrownBy(() -> account.applyEntry(Money.of("1.00", Currency.EUR)))
                .isInstanceOf(AccountNotActiveException.class);
    }

    @Test
    void entryInWrongCurrencyIsRejected() {
        Account account = Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, now);

        assertThatThrownBy(() -> account.applyEntry(Money.of("1.00", Currency.USD)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void accountIsImmutableAcrossApplyEntry() {
        Account original = Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.CUSTOMER, Currency.EUR, now);
        Account updated = original.applyEntry(Money.of("10.00", Currency.EUR));

        assertThat(original.balance()).isEqualTo(Money.zero(Currency.EUR));
        assertThat(original.version()).isZero();
        assertThat(updated).isNotSameAs(original);
    }
}
