package com.mint.infrastructure.persistence.adapter;

import com.mint.application.port.AuditEventRepository;
import com.mint.domain.audit.AuditEvent;
import com.mint.infrastructure.persistence.jpa.AuditEventEntity;
import com.mint.infrastructure.persistence.jpa.AuditEventJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Repository
public class JpaAuditEventRepositoryAdapter implements AuditEventRepository {

    private final AuditEventJpaRepository jpaRepository;

    public JpaAuditEventRepositoryAdapter(AuditEventJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public void record(AuditEvent event) {
        jpaRepository.save(new AuditEventEntity(event.id(), event.eventType(), event.aggregateId(), event.occurredAt(), event.details()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditEvent> findByAggregateId(UUID aggregateId) {
        return jpaRepository.findByAggregateId(aggregateId).stream()
                .map(e -> new AuditEvent(e.getId(), e.getEventType(), e.getAggregateId(), e.getOccurredAt(), e.getDetails()))
                .toList();
    }
}
