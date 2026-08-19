package com.mint.application.service;

import java.util.UUID;

/** The FX quote's currencies or priced amount don't match what the transfer requested. */
public final class FxQuoteMismatchException extends RuntimeException {
    public FxQuoteMismatchException(UUID quoteId, String reason) {
        super("FX quote %s does not match this transfer: %s".formatted(quoteId, reason));
    }
}
