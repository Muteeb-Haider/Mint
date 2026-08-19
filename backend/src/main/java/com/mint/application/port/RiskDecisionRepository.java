package com.mint.application.port;

import com.mint.domain.risk.RiskDecision;

import java.util.Optional;
import java.util.UUID;

public interface RiskDecisionRepository {

    void save(RiskDecision decision);

    Optional<RiskDecision> findByTransferId(UUID transferId);
}
