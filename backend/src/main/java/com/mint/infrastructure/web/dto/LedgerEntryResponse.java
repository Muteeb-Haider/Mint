package com.mint.infrastructure.web.dto;

import com.mint.domain.ledger.LedgerEntry;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntryResponse(UUID id, UUID ledgerTransactionId, UUID accountId, String currency, BigDecimal amount, Instant postedAt) {

    public static LedgerEntryResponse from(LedgerEntry entry) {
        return new LedgerEntryResponse(
                entry.id(), entry.ledgerTransactionId(), entry.accountId(), entry.amount().currency().name(), entry.amount().amount(), entry.postedAt());
    }
}
