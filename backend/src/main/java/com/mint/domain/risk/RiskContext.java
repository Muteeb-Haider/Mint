package com.mint.domain.risk;

import com.mint.domain.money.Money;

import java.util.Objects;
import java.util.UUID;

/**
 * The signals {@link RiskEngine#evaluate} needs about a transfer and its
 * sender's recent history. The application layer is responsible for
 * gathering these from account/transfer history before calling the engine
 * — the engine itself does no I/O, which is what keeps it a pure,
 * deterministic function that's trivial to unit test.
 */
public record RiskContext(
        UUID transferId,
        UUID senderAccountId,
        Money amount,
        boolean newBeneficiary,
        int transfersBySenderInLastHour,
        int recentFailedAttemptsBySender,
        long senderAccountAgeDays) {

    public RiskContext {
        Objects.requireNonNull(transferId, "transferId");
        Objects.requireNonNull(senderAccountId, "senderAccountId");
        Objects.requireNonNull(amount, "amount");
        if (transfersBySenderInLastHour < 0 || recentFailedAttemptsBySender < 0 || senderAccountAgeDays < 0) {
            throw new IllegalArgumentException("counters must not be negative");
        }
    }
}
