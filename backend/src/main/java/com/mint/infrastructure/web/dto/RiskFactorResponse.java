package com.mint.infrastructure.web.dto;

import com.mint.domain.risk.RiskFactor;

public record RiskFactorResponse(String type, int score, String explanation) {

    public static RiskFactorResponse from(RiskFactor factor) {
        return new RiskFactorResponse(factor.type().name(), factor.score(), factor.explanation());
    }
}
