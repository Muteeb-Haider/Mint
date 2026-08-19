package com.mint.infrastructure.adapter.inmemory;

import com.mint.application.port.RiskDecisionRepository;
import com.mint.domain.risk.RiskDecision;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryRiskDecisionRepository implements RiskDecisionRepository {

    private final ConcurrentHashMap<UUID, RiskDecision> byTransferId = new ConcurrentHashMap<>();

    @Override
    public void save(RiskDecision decision) {
        byTransferId.put(decision.transferId(), decision);
    }

    @Override
    public Optional<RiskDecision> findByTransferId(UUID transferId) {
        return Optional.ofNullable(byTransferId.get(transferId));
    }
}
