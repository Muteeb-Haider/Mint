package com.mint.domain.audit;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * An immutable record of something that happened to a specific aggregate
 * (a transfer, an account), independent of the Kafka domain events a full
 * event-driven build would also publish (see {@code docs/ROADMAP.md}).
 * Audit events are MINT's answer to "why did the system do X" for a human
 * investigating a specific transfer after the fact — {@code details} is
 * deliberately a plain string (a short human-readable summary) rather than
 * a typed payload, since different event types carry unrelated shapes of
 * information and this is a read-for-humans trail, not a replay log.
 */
public record AuditEvent(UUID id, String eventType, UUID aggregateId, Instant occurredAt, String details) {

    public AuditEvent {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(aggregateId, "aggregateId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(details, "details");
    }
}
