package com.mint.infrastructure.persistence.adapter;

import com.mint.application.port.RiskDecisionRepository;
import com.mint.domain.risk.RiskDecision;
import com.mint.domain.risk.RiskDecisionOutcome;
import com.mint.domain.risk.RiskFactor;
import com.mint.domain.risk.RiskFactorType;
import com.mint.infrastructure.persistence.jpa.RiskDecisionEntity;
import com.mint.infrastructure.persistence.jpa.RiskDecisionJpaRepository;
import com.mint.infrastructure.persistence.jpa.RiskFactorEntity;
import com.mint.infrastructure.persistence.jpa.RiskFactorJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaRiskDecisionRepositoryAdapter implements RiskDecisionRepository {

    private final RiskDecisionJpaRepository decisionRepository;
    private final RiskFactorJpaRepository factorRepository;

    public JpaRiskDecisionRepositoryAdapter(RiskDecisionJpaRepository decisionRepository, RiskFactorJpaRepository factorRepository) {
        this.decisionRepository = decisionRepository;
        this.factorRepository = factorRepository;
    }

    @Override
    @Transactional
    public void save(RiskDecision decision) {
        decisionRepository.save(
                new RiskDecisionEntity(decision.id(), decision.transferId(), decision.score(), decision.outcome().name(), decision.evaluatedAt()));
        for (RiskFactor factor : decision.factors()) {
            factorRepository.save(new RiskFactorEntity(decision.id(), factor.type().name(), factor.score(), factor.explanation()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RiskDecision> findByTransferId(UUID transferId) {
        return decisionRepository.findByTransferId(transferId).map(this::toDomain);
    }

    private RiskDecision toDomain(RiskDecisionEntity entity) {
        List<RiskFactor> factors = factorRepository.findByRiskDecisionId(entity.getId()).stream()
                .map(f -> new RiskFactor(RiskFactorType.valueOf(f.getType()), f.getScore(), f.getExplanation()))
                .toList();
        return new RiskDecision(
                entity.getId(), entity.getTransferId(), entity.getScore(), RiskDecisionOutcome.valueOf(entity.getOutcome()), factors, entity.getEvaluatedAt());
    }
}
