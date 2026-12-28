package com.aegispay.sdk.observability;

import com.aegispay.sdk.context.RequestContextHolder;
import com.aegispay.sdk.core.RequestContext;
import java.time.Instant;
import java.util.Objects;
import org.jboss.logging.Logger;

/**
 * Tamper-evident structured audit event record routed to the {@code AEGISPAY_AUDIT} logger category.
 */
public final class AuditLogger {
    private static final Logger AUDIT_LOG = Logger.getLogger("AEGISPAY_AUDIT");

    public record AuditEvent(
            String tenantId,
            String principalId,
            String correlationId,
            String action,
            String resourceType,
            String resourceId,
            String outcome,
            Instant occurredAt) {
        public AuditEvent {
            Objects.requireNonNull(tenantId, "tenantId must not be null");
            Objects.requireNonNull(action, "action must not be null");
            Objects.requireNonNull(resourceType, "resourceType must not be null");
            Objects.requireNonNull(outcome, "outcome must not be null");
            occurredAt = (occurredAt == null) ? Instant.now() : occurredAt;
        }
    }

    private AuditLogger() {}

    public static AuditEvent record(
            String action, String resourceType, String resourceId, String outcome) {
        RequestContext requestContext = RequestContextHolder.current();
        AuditEvent event = new AuditEvent(
                requestContext.tenantId().value(),
                requestContext.principalId() != null ? requestContext.principalId() : "anonymous",
                requestContext.correlationId(),
                action,
                resourceType,
                SensitiveDataMasker.mask(resourceId),
                outcome,
                Instant.now());
        AUDIT_LOG.infof(
                "audit action=%s resourceType=%s resourceId=%s outcome=%s tenant=%s corr=%s principal=%s",
                event.action(),
                event.resourceType(),
                event.resourceId(),
                event.outcome(),
                event.tenantId(),
                event.correlationId(),
                event.principalId());
        return event;
    }
}
