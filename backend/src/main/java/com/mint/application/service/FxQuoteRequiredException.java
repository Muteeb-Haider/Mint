package com.mint.application.service;

public final class FxQuoteRequiredException extends RuntimeException {
    public FxQuoteRequiredException() {
        super("A cross-currency transfer requires a valid fxQuoteId");
    }
}
