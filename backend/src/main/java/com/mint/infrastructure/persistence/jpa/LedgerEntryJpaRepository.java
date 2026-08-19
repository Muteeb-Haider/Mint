package com.mint.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryJpaRepository extends JpaRepository<LedgerEntryEntity, UUID> {

    List<LedgerEntryEntity> findByLedgerTransactionId(UUID ledgerTransactionId);

    List<LedgerEntryEntity> findByAccountIdOrderByPostedAtAsc(UUID accountId);

    @Query("select coalesce(sum(e.amount), 0) from LedgerEntryEntity e where e.accountId = :accountId and e.currency = :currency")
    BigDecimal sumAmountByAccountIdAndCurrency(UUID accountId, String currency);
}
