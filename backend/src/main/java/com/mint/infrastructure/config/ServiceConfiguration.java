package com.mint.infrastructure.config;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.AuditEventRepository;
import com.mint.application.port.FxQuoteRepository;
import com.mint.application.port.IdempotencyStore;
import com.mint.application.port.LedgerRepository;
import com.mint.application.port.RiskDecisionRepository;
import com.mint.application.port.TransferRepository;
import com.mint.application.service.AccountFundingService;
import com.mint.application.service.CreateTransferService;
import com.mint.application.service.ReconciliationService;
import com.mint.application.service.TransferReviewService;
import com.mint.domain.fee.FeeEngine;
import com.mint.domain.fx.DeterministicFxRateProvider;
import com.mint.domain.fx.FxRateProvider;
import com.mint.domain.risk.RiskEngine;
import com.mint.domain.risk.RiskThresholds;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the application-layer services (plain Java classes with no Spring
 * dependency — see {@code com.mint.application.service}) to the JPA
 * adapters that implement their ports. Keeping this wiring in one place
 * makes the hexagonal boundary visible: everything the domain and
 * application layers need is listed here as a port, and every bean below
 * is an infrastructure concern satisfying one.
 */
@Configuration
public class ServiceConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public FeeEngine feeEngine() {
        return FeeEngine.standard();
    }

    @Bean
    public RiskEngine riskEngine() {
        return new RiskEngine(RiskThresholds.standard());
    }

    @Bean
    public FxRateProvider fxRateProvider() {
        return new DeterministicFxRateProvider();
    }

    @Bean
    public CreateTransferService createTransferService(
            AccountRepository accountRepository,
            LedgerRepository ledgerRepository,
            TransferRepository transferRepository,
            FxQuoteRepository fxQuoteRepository,
            RiskDecisionRepository riskDecisionRepository,
            AuditEventRepository auditEventRepository,
            IdempotencyStore idempotencyStore,
            FeeEngine feeEngine,
            RiskEngine riskEngine,
            Clock clock) {
        return new CreateTransferService(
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
    }

    @Bean
    public TransferReviewService transferReviewService(
            AccountRepository accountRepository,
            LedgerRepository ledgerRepository,
            TransferRepository transferRepository,
            AuditEventRepository auditEventRepository,
            Clock clock) {
        return new TransferReviewService(accountRepository, ledgerRepository, transferRepository, auditEventRepository, clock);
    }

    @Bean
    public AccountFundingService accountFundingService(AccountRepository accountRepository, LedgerRepository ledgerRepository, Clock clock) {
        return new AccountFundingService(accountRepository, ledgerRepository, clock);
    }

    @Bean
    public ReconciliationService reconciliationService(
            AccountRepository accountRepository, LedgerRepository ledgerRepository, TransferRepository transferRepository, Clock clock) {
        return new ReconciliationService(accountRepository, ledgerRepository, transferRepository, clock);
    }
}
