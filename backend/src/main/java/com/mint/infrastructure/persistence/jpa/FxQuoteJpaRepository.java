package com.mint.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface FxQuoteJpaRepository extends JpaRepository<FxQuoteEntity, UUID> {

    /**
     * Atomically marks a quote consumed and reports whether this call did
     * it: {@code UPDATE ... WHERE id = ? AND consumed = false} affects a row
     * only the first time, which is exactly the port's "returns true only
     * once per quote" contract — no read-then-write race is possible.
     */
    @Modifying(clearAutomatically = true)
    @Query("update FxQuoteEntity q set q.consumed = true where q.id = :id and q.consumed = false")
    int markConsumedIfNotAlready(UUID id);
}
