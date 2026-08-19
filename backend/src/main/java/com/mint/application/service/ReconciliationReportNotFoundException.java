package com.mint.application.service;

import java.util.UUID;

public final class ReconciliationReportNotFoundException extends RuntimeException {
    public ReconciliationReportNotFoundException(UUID id) {
        super("No reconciliation report found (or the process has restarted since it ran): " + id);
    }
}
