package com.mint.domain.risk;

import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RiskEngineTest {

    private final RiskEngine engine = new RiskEngine(RiskThresholds.standard());
    private final Instant now = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void quietSmallTransferFromAnEstablishedAccountToAKnownBeneficiaryAllows() {
        RiskContext context = new RiskContext(
                UUID.randomUUID(), UUID.randomUUID(), Money.of("50.00", Currency.EUR), false, 1, 0, 400);

        RiskDecision decision = engine.evaluate(context, UUID.randomUUID(), now);

        assertThat(decision.outcome()).isEqualTo(RiskDecisionOutcome.ALLOW);
        assertThat(decision.score()).isZero();
        assertThat(decision.factors()).isEmpty();
    }

    @Test
    void unusuallyLargeAmountToANewBeneficiaryTriggersReviewWithExplainableFactors() {
        RiskContext context = new RiskContext(
                UUID.randomUUID(), UUID.randomUUID(), Money.of("15000.00", Currency.EUR), true, 1, 0, 400);

        RiskDecision decision = engine.evaluate(context, UUID.randomUUID(), now);

        assertThat(decision.score()).isEqualTo(45); // 25 (amount) + 20 (new beneficiary)
        assertThat(decision.outcome()).isEqualTo(RiskDecisionOutcome.REVIEW);
        assertThat(decision.factors())
                .extracting(RiskFactor::type)
                .containsExactlyInAnyOrder(RiskFactorType.UNUSUAL_AMOUNT, RiskFactorType.NEW_BENEFICIARY);
        // Every factor must carry a human-readable reason, not just a code.
        assertThat(decision.factors()).allSatisfy(f -> assertThat(f.explanation()).isNotBlank());
    }

    @Test
    void stackingEveryFactorBlocksAndScoreIsCappedAt100() {
        RiskContext context = new RiskContext(
                UUID.randomUUID(),
                UUID.randomUUID(),
                Money.of("20000.00", Currency.EUR),
                true,
                10, // rapid frequency
                5, // multiple failed attempts
                1 // brand-new account
                );

        RiskDecision decision = engine.evaluate(context, UUID.randomUUID(), now);

        // 25 + 20 + 25 + 30 + 15 = 115, capped at 100.
        assertThat(decision.score()).isEqualTo(100);
        assertThat(decision.outcome()).isEqualTo(RiskDecisionOutcome.BLOCK);
        assertThat(decision.factors()).hasSize(5);
    }

    @Test
    void rapidFrequencyAloneIsRecordedButNotEnoughToBlockAllow() {
        // A single moderate factor (25 points) stays under the 40-point REVIEW
        // threshold by design — MINT's rule set requires either one severe
        // factor or a combination before escalating, not an isolated signal.
        RiskContext context = new RiskContext(
                UUID.randomUUID(), UUID.randomUUID(), Money.of("50.00", Currency.EUR), false, 6, 0, 400);

        RiskDecision decision = engine.evaluate(context, UUID.randomUUID(), now);

        assertThat(decision.factors()).extracting(RiskFactor::type).containsExactly(RiskFactorType.RAPID_FREQUENCY);
        assertThat(decision.score()).isEqualTo(25);
        assertThat(decision.outcome()).isEqualTo(RiskDecisionOutcome.ALLOW);
    }

    @Test
    void rapidFrequencyCombinedWithAnotherFactorTriggersReview() {
        RiskContext context = new RiskContext(
                UUID.randomUUID(), UUID.randomUUID(), Money.of("50.00", Currency.EUR), true, 6, 0, 400);

        RiskDecision decision = engine.evaluate(context, UUID.randomUUID(), now);

        assertThat(decision.factors())
                .extracting(RiskFactor::type)
                .containsExactlyInAnyOrder(RiskFactorType.RAPID_FREQUENCY, RiskFactorType.NEW_BENEFICIARY);
        assertThat(decision.score()).isEqualTo(45);
        assertThat(decision.outcome()).isEqualTo(RiskDecisionOutcome.REVIEW);
    }

    @Test
    void currencyWithoutAConfiguredThresholdNeverTriggersUnusualAmount() {
        RiskThresholds thresholdsMissingEur = new RiskThresholds(java.util.Map.of(), 5, 2, 7);
        RiskEngine engineWithoutThresholds = new RiskEngine(thresholdsMissingEur);
        RiskContext context = new RiskContext(
                UUID.randomUUID(), UUID.randomUUID(), Money.of("999999.00", Currency.EUR), false, 0, 0, 400);

        RiskDecision decision = engineWithoutThresholds.evaluate(context, UUID.randomUUID(), now);

        assertThat(decision.factors()).isEmpty();
        assertThat(decision.outcome()).isEqualTo(RiskDecisionOutcome.ALLOW);
    }
}
