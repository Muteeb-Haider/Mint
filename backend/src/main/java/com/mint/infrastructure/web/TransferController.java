package com.mint.infrastructure.web;

import com.mint.application.service.CreateTransferCommand;
import com.mint.application.service.CreateTransferService;
import com.mint.application.service.TransferNotFoundException;
import com.mint.application.port.TransferRepository;
import com.mint.domain.money.Money;
import com.mint.domain.transfer.Transfer;
import com.mint.infrastructure.web.dto.CreateTransferRequest;
import com.mint.infrastructure.web.dto.TransferResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {

    private final CreateTransferService createTransferService;
    private final TransferRepository transferRepository;

    public TransferController(CreateTransferService createTransferService, TransferRepository transferRepository) {
        this.createTransferService = createTransferService;
        this.transferRepository = transferRepository;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse create(
            @RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey, @Valid @RequestBody CreateTransferRequest request) {
        Transfer transfer = createTransferService.execute(new CreateTransferCommand(
                idempotencyKey,
                request.senderAccountId(),
                request.receiverAccountId(),
                Money.of(request.amount(), request.currency()),
                request.fxQuoteId()));
        return TransferResponse.from(transfer);
    }

    @GetMapping("/{id}")
    public TransferResponse getById(@PathVariable UUID id) {
        return TransferResponse.from(transferRepository.findById(id).orElseThrow(() -> new TransferNotFoundException(id)));
    }
}
