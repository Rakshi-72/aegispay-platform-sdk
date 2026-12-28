package com.aegispay.sdk.core;

import java.net.URI;
import java.util.Map;
import java.util.Objects;

/**
 * RFC 9457 Problem Details payload shared across REST and error-mapping boundaries.
 */
public record ProblemDetail(
        URI type,
        String title,
        int status,
        String detail,
        URI instance,
        String errorCode,
        String correlationId,
        Map<String, Object> extensions) {

    public static final URI DEFAULT_TYPE = URI.create("about:blank");

    public ProblemDetail {
        type = (type == null) ? DEFAULT_TYPE : type;
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("title must not be null or blank");
        }
        if (status < 100 || status > 599) {
            throw new IllegalArgumentException("HTTP status out of range: " + status);
        }
        extensions = (extensions == null) ? Map.of() : Map.copyOf(extensions);
    }

    public static ProblemDetail of(
            int status, String title, String detail, String errorCode, String correlationId) {
        Objects.requireNonNull(errorCode, "errorCode must not be null");
        return new ProblemDetail(
                DEFAULT_TYPE, title, status, detail, null, errorCode, correlationId, Map.of());
    }
}
