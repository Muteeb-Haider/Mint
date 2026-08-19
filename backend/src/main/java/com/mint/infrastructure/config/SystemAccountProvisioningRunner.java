package com.mint.infrastructure.config;

import com.mint.application.port.AccountRepository;
import com.mint.application.service.SystemAccounts;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.Clock;

/** Ensures the per-currency system accounts exist before the application accepts traffic. */
@Component
public class SystemAccountProvisioningRunner implements CommandLineRunner {

    private final AccountRepository accountRepository;
    private final Clock clock;

    public SystemAccountProvisioningRunner(AccountRepository accountRepository, Clock clock) {
        this.accountRepository = accountRepository;
        this.clock = clock;
    }

    @Override
    public void run(String... args) {
        SystemAccounts.ensureProvisioned(accountRepository, clock.instant());
    }
}
