package com.mint.application.service;

import java.util.UUID;

public final class TransferNotFoundException extends RuntimeException {
    public TransferNotFoundException(UUID transferId) {
        super("Transfer not found: " + transferId);
    }
}
