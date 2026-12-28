package com.aegispay.sdk.core;

import java.util.Locale;
import java.util.Objects;

/**
 * Immutable cross-boundary request context carried via Java 25 {@code ScopedValue}
 * and propagated across HTTP, gRPC, and Kafka headers.
 */
public record RequestContext(
        TenantId tenantId,
        String correlationId,
        String causationId,
        String requestId,
        String principalId,
        String apiVersion,
        String idempotencyKey,
        Locale locale) {

    public RequestContext {
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        correlationId = requireNonBlank(correlationId, "correlationId");
        requestId = requireNonBlank(requestId, "requestId");
        apiVersion = (apiVersion == null || apiVersion.isBlank()) ? "v1" : apiVersion;
        locale = (locale == null) ? Locale.ROOT : locale;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be null or blank");
        }
        return value;
    }
}
