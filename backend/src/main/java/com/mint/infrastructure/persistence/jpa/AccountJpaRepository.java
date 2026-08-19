package com.mint.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.UUID;

public interface AccountJpaRepository extends JpaRepository<AccountEntity, UUID> {

    /**
     * The explicit compare-and-swap {@code JpaAccountRepositoryAdapter#save}
     * relies on, rather than depending on Hibernate's dirty-checking +
     * {@code @Version} merge semantics (which has a well-known gotcha for
     * entities with a primitive {@code @Version} field and a manually
     * assigned, non-generated id: {@code save()}'s new-vs-existing
     * inference can misfire). This query is unambiguous either way: it
     * updates and bumps the version by exactly one only if the row is still
     * at {@code expectedVersion}, and reports how many rows that affected.
     */
    @Modifying(clearAutomatically = true)
    @Query("update AccountEntity a set a.balance = :balance, a.status = :status, a.version = a.version + 1 "
            + "where a.id = :id and a.version = :expectedVersion")
    int updateIfVersionMatches(UUID id, BigDecimal balance, String status, long expectedVersion);
}
