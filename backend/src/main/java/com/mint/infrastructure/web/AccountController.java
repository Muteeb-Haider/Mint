package com.mint.infrastructure.web;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.LedgerRepository;
import com.mint.application.service.AccountFundingService;
import com.mint.application.service.AccountNotFoundException;
import com.mint.domain.account.Account;
import com.mint.domain.account.AccountType;
import com.mint.domain.money.Money;
import com.mint.infrastructure.web.dto.AccountResponse;
import com.mint.infrastructure.web.dto.BalanceResponse;
import com.mint.infrastructure.web.dto.CreateAccountRequest;
import com.mint.infrastructure.web.dto.FundAccountRequest;
import com.mint.infrastructure.web.dto.LedgerEntryResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountRepository accountRepository;
    private final LedgerRepository ledgerRepository;
    private final AccountFundingService accountFundingService;
    private final Clock clock;

    public AccountController(AccountRepository accountRepository, LedgerRepository ledgerRepository, AccountFundingService accountFundingService, Clock clock) {
        this.accountRepository = accountRepository;
        this.ledgerRepository = ledgerRepository;
        this.accountFundingService = accountFundingService;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(@Valid @RequestBody CreateAccountRequest request) {
        Account account = Account.open(UUID.randomUUID(), request.ownerId(), AccountType.CUSTOMER, request.currency(), clock.instant());
        return AccountResponse.from(accountRepository.insert(account));
    }

    @GetMapping("/{id}")
    public AccountResponse getById(@PathVariable UUID id) {
        return AccountResponse.from(accountRepository.findById(id).orElseThrow(() -> new AccountNotFoundException(id)));
    }

    @GetMapping("/{id}/balance")
    public BalanceResponse getBalance(@PathVariable UUID id) {
        return BalanceResponse.from(accountRepository.findById(id).orElseThrow(() -> new AccountNotFoundException(id)));
    }

    @GetMapping("/{id}/transactions")
    public List<LedgerEntryResponse> getTransactions(@PathVariable UUID id) {
        accountRepository.findById(id).orElseThrow(() -> new AccountNotFoundException(id));
        return ledgerRepository.findEntriesByAccount(id).stream().map(LedgerEntryResponse::from).toList();
    }

    /** Demo-only funding endpoint — see {@link FundAccountRequest}. */
    @PostMapping("/{id}/demo-funding")
    public AccountResponse fund(@PathVariable UUID id, @Valid @RequestBody FundAccountRequest request) {
        Account account = accountRepository.findById(id).orElseThrow(() -> new AccountNotFoundException(id));
        return AccountResponse.from(accountFundingService.fund(id, Money.of(request.amount(), account.currency())));
    }
}
