package com.mint.application.service;

import java.util.UUID;

public final class FxQuoteAlreadyUsedException extends RuntimeException {
    public FxQuoteAlreadyUsedException(UUID quoteId) {
        super("FX quote already used: " + quoteId);
    }
}
