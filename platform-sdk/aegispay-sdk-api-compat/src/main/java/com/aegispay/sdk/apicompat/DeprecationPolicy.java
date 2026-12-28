package com.aegispay.sdk.apicompat;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Formats RFC 8594 / RFC 9745 API deprecation headers ({@code Deprecation}, {@code Sunset}, {@code Link}).
 */
public record DeprecationPolicy(
        Instant deprecatedAt,
        Instant sunsetAt,
        String successorUri) {

    public DeprecationPolicy {
        Objects.requireNonNull(deprecatedAt, "deprecatedAt must not be null");
        Objects.requireNonNull(sunsetAt, "sunsetAt must not be null");
        if (!sunsetAt.isAfter(deprecatedAt)) {
            throw new IllegalArgumentException("sunsetAt must be strictly after deprecatedAt");
        }
    }

    public Map<String, String> toHeaders() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Deprecation", "@" + deprecatedAt.getEpochSecond());
        headers.put("Sunset", DateTimeFormatter.RFC_1123_DATE_TIME.format(sunsetAt.atOffset(ZoneOffset.UTC)));
        if (successorUri != null && !successorUri.isBlank()) {
            headers.put("Link", "<" + successorUri + ">; rel=\"successor-version\"");
        }
        return Map.copyOf(headers);
    }
}
