package com.mint.infrastructure.web;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.LedgerRepository;
import com.mint.application.service.AccountFundingService;
import com.mint.domain.account.Account;
import com.mint.domain.account.AccountType;
import com.mint.domain.money.Currency;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AccountRepository accountRepository;

    @MockBean
    private LedgerRepository ledgerRepository;

    @MockBean
    private AccountFundingService accountFundingService;

    @org.springframework.boot.test.context.TestConfiguration
    static class ClockConfig {
        @org.springframework.context.annotation.Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-08-19T12:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Test
    void getByIdReturnsAccountDetails() throws Exception {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        Account account = Account.open(id, owner, AccountType.CUSTOMER, Currency.EUR, Instant.parse("2026-08-19T12:00:00Z"));
        when(accountRepository.findById(id)).thenReturn(Optional.of(account));

        mockMvc.perform(get("/api/v1/accounts/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void getByIdReturns404WhenAccountMissing() throws Exception {
        UUID id = UUID.randomUUID();
        when(accountRepository.findById(id)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/accounts/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void createRejectsMissingCurrency() throws Exception {
        String body = "{\"ownerId\":\"" + UUID.randomUUID() + "\"}";

        mockMvc.perform(post("/api/v1/accounts").contentType("application/json").content(body)).andExpect(status().isBadRequest());
    }
}
