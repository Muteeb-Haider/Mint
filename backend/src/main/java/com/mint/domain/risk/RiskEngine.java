package com.mint.domain.risk;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A deterministic, rule-based risk engine: fixed weights per triggered
 * factor, summed and capped at 100, mapped to an outcome by fixed
 * thresholds. This is explicitly <strong>not</strong> a fraud-detection
 * model — there is no learning, no historical calibration against real
 * fraud outcomes, and no claim that these weights or thresholds catch real
 * fraud. It exists to demonstrate an <em>explainable decision pipeline</em>:
 * every point of the score traces to one named, human-readable factor (see
 * {@link RiskFactor}), which is the property a real system's risk team
 * needs regardless of whether the underlying model is a rule set or ML.
 */
public final class RiskEngine {

    private static final int UNUSUAL_AMOUNT_SCORE = 25;
    private static final int NEW_BENEFICIARY_SCORE = 20;
    private static final int RAPID_FREQUENCY_SCORE = 25;
    private static final int MULTIPLE_FAILED_ATTEMPTS_SCORE = 30;
    private static final int NEW_ACCOUNT_SCORE = 15;

    private static final int BLOCK_THRESHOLD = 80;
    private static final int REVIEW_THRESHOLD = 40;

    private final RiskThresholds thresholds;

    public RiskEngine(RiskThresholds thresholds) {
        this.thresholds = thresholds;
    }

    public RiskDecision evaluate(RiskContext context, UUID decisionId, Instant now) {
        List<RiskFactor> factors = new ArrayList<>();

        var amountThreshold = thresholds.unusualAmountThreshold().get(context.amount().currency());
        if (amountThreshold != null && context.amount().isGreaterThanOrEqualTo(amountThreshold)) {
            factors.add(new RiskFactor(
                    RiskFactorType.UNUSUAL_AMOUNT,
                    UNUSUAL_AMOUNT_SCORE,
                    "Amount %s is at or above the %s threshold".formatted(context.amount(), amountThreshold)));
        }

        if (context.newBeneficiary()) {
            factors.add(new RiskFactor(
                    RiskFactorType.NEW_BENEFICIARY, NEW_BENEFICIARY_SCORE, "Sender has not transferred to this account before"));
        }

        if (context.transfersBySenderInLastHour() > thresholds.rapidFrequencyCountPerHour()) {
            factors.add(new RiskFactor(
                    RiskFactorType.RAPID_FREQUENCY,
                    RAPID_FREQUENCY_SCORE,
                    "%d transfers by this sender in the last hour exceeds the threshold of %d"
                            .formatted(context.transfersBySenderInLastHour(), thresholds.rapidFrequencyCountPerHour())));
        }

        if (context.recentFailedAttemptsBySender() >= thresholds.failedAttemptsThreshold()) {
            factors.add(new RiskFactor(
                    RiskFactorType.MULTIPLE_FAILED_ATTEMPTS,
                    MULTIPLE_FAILED_ATTEMPTS_SCORE,
                    "%d recent failed attempts by this sender meets or exceeds the threshold of %d"
                            .formatted(context.recentFailedAttemptsBySender(), thresholds.failedAttemptsThreshold())));
        }

        if (context.senderAccountAgeDays() < thresholds.newAccountAgeDays()) {
            factors.add(new RiskFactor(
                    RiskFactorType.NEW_ACCOUNT,
                    NEW_ACCOUNT_SCORE,
                    "Sender account is %d day(s) old, below the %d day new-account threshold"
                            .formatted(context.senderAccountAgeDays(), thresholds.newAccountAgeDays())));
        }

        int totalScore = Math.min(100, factors.stream().mapToInt(RiskFactor::score).sum());
        RiskDecisionOutcome outcome = outcomeFor(totalScore);

        return new RiskDecision(decisionId, context.transferId(), totalScore, outcome, factors, now);
    }

    private RiskDecisionOutcome outcomeFor(int score) {
        if (score >= BLOCK_THRESHOLD) {
            return RiskDecisionOutcome.BLOCK;
        }
        if (score >= REVIEW_THRESHOLD) {
            return RiskDecisionOutcome.REVIEW;
        }
        return RiskDecisionOutcome.ALLOW;
    }
}
