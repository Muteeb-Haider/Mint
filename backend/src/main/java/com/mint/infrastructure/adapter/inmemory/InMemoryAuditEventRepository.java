package com.mint.infrastructure.adapter.inmemory;

import com.mint.application.port.AuditEventRepository;
import com.mint.domain.audit.AuditEvent;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class InMemoryAuditEventRepository implements AuditEventRepository {

    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<AuditEvent>> byAggregateId = new ConcurrentHashMap<>();

    @Override
    public void record(AuditEvent event) {
        byAggregateId.computeIfAbsent(event.aggregateId(), k -> new CopyOnWriteArrayList<>()).add(event);
    }

    @Override
    public List<AuditEvent> findByAggregateId(UUID aggregateId) {
        return List.copyOf(byAggregateId.getOrDefault(aggregateId, new CopyOnWriteArrayList<>()));
    }
}
