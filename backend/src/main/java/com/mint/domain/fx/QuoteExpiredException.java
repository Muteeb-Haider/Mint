package com.mint.domain.fx;

import java.time.Instant;
import java.util.UUID;

/**
 * Thrown when a transfer tries to execute against an {@link FXQuote} whose
 * {@code expiresAt} has passed. The system never silently substitutes a
 * fresh rate for an expired quote — the caller must request a new one and
 * explicitly accept whatever rate it carries.
 */
public final class QuoteExpiredException extends RuntimeException {

    public QuoteExpiredException(UUID quoteId, Instant expiresAt) {
        super("FX quote %s expired at %s".formatted(quoteId, expiresAt));
    }
}
