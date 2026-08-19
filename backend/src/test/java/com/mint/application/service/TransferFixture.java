package com.mint.application.service;

import com.mint.domain.account.Account;
import com.mint.domain.account.AccountType;
import com.mint.domain.fee.FeeEngine;
import com.mint.domain.fx.DeterministicFxRateProvider;
import com.mint.domain.fx.FXQuote;
import com.mint.domain.fx.FxRateProvider;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.domain.risk.RiskEngine;
import com.mint.domain.risk.RiskThresholds;
import com.mint.infrastructure.adapter.inmemory.InMemoryAccountRepository;
import com.mint.infrastructure.adapter.inmemory.InMemoryAuditEventRepository;
import com.mint.infrastructure.adapter.inmemory.InMemoryFxQuoteRepository;
import com.mint.infrastructure.adapter.inmemory.InMemoryIdempotencyStore;
import com.mint.infrastructure.adapter.inmemory.InMemoryLedgerRepository;
import com.mint.infrastructure.adapter.inmemory.InMemoryRiskDecisionRepository;
import com.mint.infrastructure.adapter.inmemory.InMemoryTransferRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Wires the full transfer pipeline against in-memory adapters — no Docker, no Spring context. */
final class TransferFixture {

    final InMemoryAccountRepository accountRepository = new InMemoryAccountRepository();
    final InMemoryLedgerRepository ledgerRepository = new InMemoryLedgerRepository();
    final InMemoryTransferRepository transferRepository = new InMemoryTransferRepository();
    final InMemoryFxQuoteRepository fxQuoteRepository = new InMemoryFxQuoteRepository();
    final InMemoryRiskDecisionRepository riskDecisionRepository = new InMemoryRiskDecisionRepository();
    final InMemoryAuditEventRepository auditEventRepository = new InMemoryAuditEventRepository();
    final InMemoryIdempotencyStore idempotencyStore = new InMemoryIdempotencyStore();
    final FeeEngine feeEngine = FeeEngine.standard();
    final RiskEngine riskEngine = new RiskEngine(RiskThresholds.standard());
    final FxRateProvider fxRateProvider = new DeterministicFxRateProvider();
    final MutableClock clock;
    final CreateTransferService createTransferService;
    final TransferReviewService transferReviewService;
    final AccountFundingService fundingService;

    TransferFixture(Instant now) {
        this.clock = new MutableClock(now);
        SystemAccounts.ensureProvisioned(accountRepository, now);
        this.createTransferService = new CreateTransferService(
                accountRepository,
                ledgerRepository,
                transferRepository,
                fxQuoteRepository,
                riskDecisionRepository,
                auditEventRepository,
                idempotencyStore,
                feeEngine,
                riskEngine,
                clock);
        this.transferReviewService =
                new TransferReviewService(accountRepository, ledgerRepository, transferRepository, auditEventRepository, clock);
        this.fundingService = new AccountFundingService(accountRepository, ledgerRepository, clock);
    }

    Account openAndFundCustomer(Currency currency, String amount) {
        UUID accountId = UUID.randomUUID();
        Account account = Account.open(accountId, UUID.randomUUID(), AccountType.CUSTOMER, currency, clock.instant());
        accountRepository.insert(account);
        return fundingService.fund(accountId, Money.of(amount, currency));
    }

    Account openCustomer(Currency currency) {
        UUID accountId = UUID.randomUUID();
        Account account = Account.open(accountId, UUID.randomUUID(), AccountType.CUSTOMER, currency, clock.instant());
        return accountRepository.insert(account);
    }

    FXQuote quoteFor(Currency base, Currency quoteCurrency, Money baseAmount, Duration validity) {
        var rate = fxRateProvider.rateFor(base, quoteCurrency, clock.instant());
        FXQuote quote = FXQuote.create(UUID.randomUUID(), rate, baseAmount, validity, clock.instant());
        fxQuoteRepository.save(quote);
        return quote;
    }
}
