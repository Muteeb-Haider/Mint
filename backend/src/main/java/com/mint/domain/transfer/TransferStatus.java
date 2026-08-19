package com.mint.domain.transfer;

/**
 * The lifecycle states of a {@link Transfer}. See {@link TransferStateMachine}
 * for which transitions between these are legal.
 */
public enum TransferStatus {
    CREATED,
    VALIDATING,
    RISK_CHECK,
    PROCESSING,
    COMPLETED,
    FAILED,
    REVERSED,
    REQUIRES_REVIEW
}
