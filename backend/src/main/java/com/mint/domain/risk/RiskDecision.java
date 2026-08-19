package com.mint.domain.risk;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The explainable output of {@link RiskEngine#evaluate}: a score, the
 * factors that produced it, and the resulting {@link RiskDecisionOutcome}.
 * Every field needed to answer "why was this transfer flagged" is here —
 * there is no hidden model state to consult.
 */
public record RiskDecision(
        UUID id, UUID transferId, int score, RiskDecisionOutcome outcome, List<RiskFactor> factors, Instant evaluatedAt) {

    public RiskDecision {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(transferId, "transferId");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(factors, "factors");
        Objects.requireNonNull(evaluatedAt, "evaluatedAt");
        factors = List.copyOf(factors);
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("score must be between 0 and 100");
        }
    }
}
