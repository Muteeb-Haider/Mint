package com.mint.domain.money;

/** Thrown when an operation combines two {@link Money} values in different currencies. */
public final class CurrencyMismatchException extends RuntimeException {

    public CurrencyMismatchException(Currency expected, Currency actual) {
        super("Currency mismatch: expected %s but got %s".formatted(expected, actual));
    }
}
