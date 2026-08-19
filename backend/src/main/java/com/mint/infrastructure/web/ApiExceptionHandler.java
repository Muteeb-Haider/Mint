package com.mint.infrastructure.web;

import com.mint.application.port.OptimisticLockConflictException;
import com.mint.application.service.AccountNotFoundException;
import com.mint.application.service.FxQuoteAlreadyUsedException;
import com.mint.application.service.FxQuoteMismatchException;
import com.mint.application.service.FxQuoteNotFoundException;
import com.mint.application.service.FxQuoteRequiredException;
import com.mint.application.service.ReconciliationReportNotFoundException;
import com.mint.application.service.RiskDecisionNotFoundException;
import com.mint.application.service.TransferInProgressException;
import com.mint.application.service.TransferNotFoundException;
import com.mint.domain.account.AccountNotActiveException;
import com.mint.domain.account.InsufficientFundsException;
import com.mint.domain.fx.QuoteExpiredException;
import com.mint.domain.idempotency.IdempotencyKeyConflictException;
import com.mint.infrastructure.web.dto.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/**
 * Translates domain/application exceptions into HTTP responses. Every
 * response body is an {@link ErrorResponse} — a short code and a message
 * safe to show a client, never a stack trace (see SECURITY.md's "safe
 * error responses" requirement).
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler({
        AccountNotFoundException.class,
        FxQuoteNotFoundException.class,
        TransferNotFoundException.class,
        RiskDecisionNotFoundException.class,
        ReconciliationReportNotFoundException.class
    })
    public ResponseEntity<ErrorResponse> handleNotFound(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponse.of("NOT_FOUND", e.getMessage()));
    }

    @ExceptionHandler({
        IdempotencyKeyConflictException.class,
        TransferInProgressException.class,
        FxQuoteAlreadyUsedException.class,
        OptimisticLockConflictException.class
    })
    public ResponseEntity<ErrorResponse> handleConflict(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.of("CONFLICT", e.getMessage()));
    }

    @ExceptionHandler(QuoteExpiredException.class)
    public ResponseEntity<ErrorResponse> handleGone(QuoteExpiredException e) {
        return ResponseEntity.status(HttpStatus.GONE).body(ErrorResponse.of("QUOTE_EXPIRED", e.getMessage()));
    }

    @ExceptionHandler({
        FxQuoteRequiredException.class,
        FxQuoteMismatchException.class,
        InsufficientFundsException.class,
        AccountNotActiveException.class,
        IllegalArgumentException.class,
        IllegalStateException.class
    })
    public ResponseEntity<ErrorResponse> handleBadRequest(RuntimeException e) {
        return ResponseEntity.badRequest().body(ErrorResponse.of("BAD_REQUEST", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + " " + fe.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("Validation failed");
        return ResponseEntity.badRequest().body(ErrorResponse.of("VALIDATION_FAILED", message));
    }

    /**
     * Thrown (Spring Framework 6.1+) for constraint violations on simple
     * method parameters — e.g. {@code @RequestHeader @NotBlank} — and, when
     * a method mixes those with a {@code @Valid @RequestBody} parameter,
     * for that body's field errors too, in place of a separate {@link
     * MethodArgumentNotValidException}.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException e) {
        String message = e.getAllValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream())
                .map(error -> error.getDefaultMessage() == null ? error.toString() : error.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("Validation failed");
        return ResponseEntity.badRequest().body(ErrorResponse.of("VALIDATION_FAILED", message));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingHeader(MissingRequestHeaderException e) {
        return ResponseEntity.badRequest().body(ErrorResponse.of("VALIDATION_FAILED", e.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        log.error("Unhandled exception while processing request", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("INTERNAL_ERROR", "An unexpected error occurred"));
    }
}
