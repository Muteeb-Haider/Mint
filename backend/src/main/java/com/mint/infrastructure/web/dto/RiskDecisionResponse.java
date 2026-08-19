package com.mint.infrastructure.web.dto;

import com.mint.domain.risk.RiskDecision;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RiskDecisionResponse(UUID id, UUID transferId, int score, String outcome, List<RiskFactorResponse> factors, Instant evaluatedAt) {

    public static RiskDecisionResponse from(RiskDecision decision) {
        return new RiskDecisionResponse(
                decision.id(),
                decision.transferId(),
                decision.score(),
                decision.outcome().name(),
                decision.factors().stream().map(RiskFactorResponse::from).toList(),
                decision.evaluatedAt());
    }
}
