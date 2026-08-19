package com.mint.domain.transfer;

public final class InvalidTransferStateTransitionException extends RuntimeException {

    public InvalidTransferStateTransitionException(TransferStatus from, TransferStatus to) {
        super("Cannot transition a transfer from %s to %s".formatted(from, to));
    }
}
