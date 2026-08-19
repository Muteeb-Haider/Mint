package com.mint.application.service;

import com.mint.domain.money.Money;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

/**
 * Hashes the semantically-relevant fields of a transfer request into a
 * short fingerprint, so {@link com.mint.application.port.IdempotencyStore}
 * can detect an {@code Idempotency-Key} being reused for a genuinely
 * different request (see {@code IdempotencyKeyConflictException}).
 */
final class RequestFingerprint {

    private RequestFingerprint() {}

    static String of(UUID senderAccountId, UUID receiverAccountId, Money requestedAmount, UUID fxQuoteId) {
        String canonical = String.join(
                "|",
                senderAccountId.toString(),
                receiverAccountId.toString(),
                requestedAmount.currency().toString(),
                requestedAmount.amount().toPlainString(),
                fxQuoteId == null ? "" : fxQuoteId.toString());
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is a JDK-mandatory algorithm (JLS/JCA baseline); this cannot happen on any conforming JVM.
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
