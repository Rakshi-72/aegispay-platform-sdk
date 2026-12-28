package com.aegispay.sdk.context;

/**
 * Canonical cross-boundary metadata keys propagated across HTTP, gRPC, and Kafka.
 * Note: tenantId is propagated internally after auth verification and NEVER trusted from external client headers.
 */
public final class ContextHeaders {
    public static final String CORRELATION_ID = "X-Correlation-Id";
    public static final String CAUSATION_ID = "X-Causation-Id";
    public static final String REQUEST_ID = "X-Request-Id";
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    public static final String ACCEPT_VERSION = "Accept-Version";
    public static final String TRACEPARENT = "traceparent";
    public static final String TENANT_ID_INTERNAL = "X-Aegis-Tenant-Id";

    private ContextHeaders() {}
}
