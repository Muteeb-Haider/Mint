package com.mint.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "risk_decisions")
public class RiskDecisionEntity {

    @Id
    private UUID id;

    @Column(name = "transfer_id", nullable = false)
    private UUID transferId;

    @Column(name = "score", nullable = false)
    private int score;

    @Column(name = "outcome", nullable = false, length = 16)
    private String outcome;

    @Column(name = "evaluated_at", nullable = false)
    private Instant evaluatedAt;

    protected RiskDecisionEntity() {}

    public RiskDecisionEntity(UUID id, UUID transferId, int score, String outcome, Instant evaluatedAt) {
        this.id = id;
        this.transferId = transferId;
        this.score = score;
        this.outcome = outcome;
        this.evaluatedAt = evaluatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTransferId() {
        return transferId;
    }

    public int getScore() {
        return score;
    }

    public String getOutcome() {
        return outcome;
    }

    public Instant getEvaluatedAt() {
        return evaluatedAt;
    }
}
