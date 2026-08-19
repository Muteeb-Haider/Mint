package com.mint.application.port;

import com.mint.domain.audit.AuditEvent;

import java.util.List;
import java.util.UUID;

public interface AuditEventRepository {

    void record(AuditEvent event);

    List<AuditEvent> findByAggregateId(UUID aggregateId);
}
