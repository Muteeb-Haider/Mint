package com.mint.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transfer_attempts")
public class TransferAttemptEntity {

    @Id
    private UUID id;

    @Column(name = "transfer_id", nullable = false)
    private UUID transferId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(name = "resulting_status", nullable = false, length = 24)
    private String resultingStatus;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at", nullable = false)
    private Instant finishedAt;

    protected TransferAttemptEntity() {}

    public TransferAttemptEntity(
            UUID id, UUID transferId, int attemptNumber, String resultingStatus, String failureReason, Instant startedAt, Instant finishedAt) {
        this.id = id;
        this.transferId = transferId;
        this.attemptNumber = attemptNumber;
        this.resultingStatus = resultingStatus;
        this.failureReason = failureReason;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTransferId() {
        return transferId;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public String getResultingStatus() {
        return resultingStatus;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }
}
