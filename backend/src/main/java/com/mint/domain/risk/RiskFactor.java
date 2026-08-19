package com.mint.domain.risk;

import java.util.Objects;

/** One contribution to a {@link RiskDecision}'s total score, with a human-readable reason. */
public record RiskFactor(RiskFactorType type, int score, String explanation) {

    public RiskFactor {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(explanation, "explanation");
        if (score < 0) {
            throw new IllegalArgumentException("score must not be negative");
        }
    }
}
