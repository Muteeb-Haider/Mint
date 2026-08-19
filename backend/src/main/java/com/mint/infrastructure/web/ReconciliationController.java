package com.mint.infrastructure.web;

import com.mint.application.service.ReconciliationReportNotFoundException;
import com.mint.application.service.ReconciliationService;
import com.mint.domain.reconciliation.ReconciliationReport;
import com.mint.infrastructure.web.dto.ReconciliationResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reconciliation reports are computed on demand and cached in memory by
 * this controller for later retrieval by id — they are not persisted to
 * Postgres. A full report history would need its own table and is a
 * reasonable next step (see {@code docs/ROADMAP.md}), but out of scope for
 * this vertical slice: what matters here is that every number in a report
 * is freshly, correctly measured, not where it's stored afterward.
 */
@RestController
@RequestMapping("/api/v1/reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;
    private final Map<UUID, ReconciliationReport> reports = new ConcurrentHashMap<>();

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.CREATED)
    public ReconciliationResponse run() {
        ReconciliationReport report = reconciliationService.run();
        reports.put(report.id(), report);
        return ReconciliationResponse.from(report);
    }

    @GetMapping("/{id}")
    public ReconciliationResponse getById(@PathVariable UUID id) {
        ReconciliationReport report = reports.get(id);
        if (report == null) {
            throw new ReconciliationReportNotFoundException(id);
        }
        return ReconciliationResponse.from(report);
    }
}
