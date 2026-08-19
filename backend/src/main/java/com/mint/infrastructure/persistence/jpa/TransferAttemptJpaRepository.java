package com.mint.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TransferAttemptJpaRepository extends JpaRepository<TransferAttemptEntity, UUID> {

    List<TransferAttemptEntity> findByTransferId(UUID transferId);
}
