package com.mint.application.service;

import java.util.UUID;

public final class RiskDecisionNotFoundException extends RuntimeException {
    public RiskDecisionNotFoundException(UUID transferId) {
        super("No risk decision recorded for transfer: " + transferId);
    }
}
