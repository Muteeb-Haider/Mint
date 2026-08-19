package com.mint.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "risk_factors")
public class RiskFactorEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "risk_decision_id", nullable = false)
    private UUID riskDecisionId;

    @Column(name = "type", nullable = false, length = 32)
    private String type;

    @Column(name = "score", nullable = false)
    private int score;

    @Column(name = "explanation", nullable = false)
    private String explanation;

    protected RiskFactorEntity() {}

    public RiskFactorEntity(UUID riskDecisionId, String type, int score, String explanation) {
        this.riskDecisionId = riskDecisionId;
        this.type = type;
        this.score = score;
        this.explanation = explanation;
    }

    public UUID getRiskDecisionId() {
        return riskDecisionId;
    }

    public String getType() {
        return type;
    }

    public int getScore() {
        return score;
    }

    public String getExplanation() {
        return explanation;
    }
}
