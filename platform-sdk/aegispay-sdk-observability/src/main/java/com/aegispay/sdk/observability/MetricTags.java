package com.aegispay.sdk.observability;

/**
 * Standard Micrometer / OpenTelemetry tag keys across all AegisPay services.
 */
public final class MetricTags {
    public static final String TENANT = "tenant_id";
    public static final String API_VERSION = "api_version";
    public static final String ARCH_STYLE = "arch_style";
    public static final String OUTCOME = "outcome";
    public static final String CACHE_TIER = "cache_tier";
    public static final String CACHE_NAME = "cache_name";

    private MetricTags() {}
}
