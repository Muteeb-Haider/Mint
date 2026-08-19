package com.mint.infrastructure.web.dto;

import java.time.Instant;

/** A deliberately minimal error body: an error code, a message safe to show a client, and when it happened — never a stack trace. */
public record ErrorResponse(String error, String message, Instant timestamp) {

    public static ErrorResponse of(String error, String message) {
        return new ErrorResponse(error, message, Instant.now());
    }
}
