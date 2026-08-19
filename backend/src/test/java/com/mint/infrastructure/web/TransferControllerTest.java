package com.mint.infrastructure.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mint.application.port.TransferRepository;
import com.mint.application.service.CreateTransferCommand;
import com.mint.application.service.CreateTransferService;
import com.mint.application.service.TransferInProgressException;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.domain.transfer.Transfer;
import com.mint.domain.transfer.TransferStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransferController.class)
class TransferControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CreateTransferService createTransferService;

    @MockBean
    private TransferRepository transferRepository;

    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void createReturns201WithTheCompletedTransfer() throws Exception {
        UUID sender = UUID.randomUUID();
        UUID receiver = UUID.randomUUID();
        Transfer transfer = Transfer.create(
                        UUID.randomUUID(), "k1", sender, receiver, Money.of("100.00", Currency.EUR), Money.of("1.00", Currency.EUR), null, Money.of("100.00", Currency.EUR), now)
                .transitionTo(TransferStatus.VALIDATING, now)
                .transitionTo(TransferStatus.RISK_CHECK, now)
                .transitionTo(TransferStatus.PROCESSING, now)
                .transitionTo(TransferStatus.COMPLETED, now);
        when(createTransferService.execute(any(CreateTransferCommand.class))).thenReturn(transfer);

        String body = """
                {"senderAccountId":"%s","receiverAccountId":"%s","amount":100.00,"currency":"EUR"}
                """.formatted(sender, receiver);

        mockMvc.perform(post("/api/v1/transfers").header("Idempotency-Key", "k1").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.requestedCurrency").value("EUR"));
    }

    @Test
    void createWithoutIdempotencyKeyHeaderIsRejected() throws Exception {
        String body = """
                {"senderAccountId":"%s","receiverAccountId":"%s","amount":10.00,"currency":"EUR"}
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post("/api/v1/transfers").contentType("application/json").content(body)).andExpect(status().isBadRequest());
    }

    @Test
    void createWithNegativeAmountIsRejectedByValidation() throws Exception {
        String body = """
                {"senderAccountId":"%s","receiverAccountId":"%s","amount":-5.00,"currency":"EUR"}
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post("/api/v1/transfers").header("Idempotency-Key", "k2").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    void concurrentDuplicateInProgressMapsToConflict() throws Exception {
        when(createTransferService.execute(any(CreateTransferCommand.class))).thenThrow(new TransferInProgressException("k3"));
        String body = """
                {"senderAccountId":"%s","receiverAccountId":"%s","amount":10.00,"currency":"EUR"}
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post("/api/v1/transfers").header("Idempotency-Key", "k3").contentType("application/json").content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));
    }

    @Test
    void getByIdReturns404WhenMissing() throws Exception {
        UUID id = UUID.randomUUID();
        when(transferRepository.findById(id)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/transfers/" + id)).andExpect(status().isNotFound());
    }
}
