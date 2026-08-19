package com.mint.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TransferJpaRepository extends JpaRepository<TransferEntity, UUID> {

    @Query("select (count(t) > 0) from TransferEntity t where t.senderAccountId = :senderId "
            + "and t.receiverAccountId = :receiverId and t.status = 'COMPLETED'")
    boolean existsCompletedBetween(UUID senderId, UUID receiverId);

    @Query("select count(t) from TransferEntity t where t.senderAccountId = :senderId and t.createdAt >= :since")
    long countBySenderSince(UUID senderId, Instant since);

    @Query("select count(t) from TransferEntity t where t.senderAccountId = :senderId "
            + "and t.status = 'FAILED' and t.updatedAt >= :since")
    long countFailedBySenderSince(UUID senderId, Instant since);

    List<TransferEntity> findAll();
}
