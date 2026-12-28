package com.aegispay.sdk.messaging;

import java.time.Instant;
import java.util.Objects;

/**
 * Canonical cross-service event envelope carrying ordering, correlation, and schema metadata.
 */
public record EventEnvelope<T>(
        String eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        String tenantId,
        String correlationId,
        String causationId,
        String source,
        T payload) {

    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(eventType, "eventType must not be null");
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
        occurredAt = (occurredAt == null) ? Instant.now() : occurredAt;
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be >= 1");
        }
    }
}
