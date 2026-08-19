package com.mint.application.service;

import java.util.UUID;

public final class FxQuoteNotFoundException extends RuntimeException {
    public FxQuoteNotFoundException(UUID quoteId) {
        super("FX quote not found: " + quoteId);
    }
}
