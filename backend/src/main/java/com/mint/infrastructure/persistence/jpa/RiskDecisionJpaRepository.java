package com.mint.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RiskDecisionJpaRepository extends JpaRepository<RiskDecisionEntity, UUID> {

    Optional<RiskDecisionEntity> findByTransferId(UUID transferId);
}
