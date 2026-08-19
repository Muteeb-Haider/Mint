package com.mint.domain.risk;

/** Deterministic, rule-based signals the risk engine checks. See {@link RiskEngine} for scoring. */
public enum RiskFactorType {
    UNUSUAL_AMOUNT,
    NEW_BENEFICIARY,
    RAPID_FREQUENCY,
    MULTIPLE_FAILED_ATTEMPTS,
    NEW_ACCOUNT
}
