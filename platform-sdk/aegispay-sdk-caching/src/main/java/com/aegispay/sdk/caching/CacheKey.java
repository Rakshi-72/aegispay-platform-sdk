package com.aegispay.sdk.caching;

import com.aegispay.sdk.core.TenantId;
import java.util.Objects;

/**
 * Builds tenant-isolated, versioned cache keys preventing cross-tenant collisions
 * and enabling instant bulk invalidation via version bumps.
 */
public final class CacheKey {

    private CacheKey() {}

    public static String of(TenantId tenantId, String cacheName, String version, String key) {
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        requireNonBlank(cacheName, "cacheName");
        requireNonBlank(version, "version");
        requireNonBlank(key, "key");
        return "t:" + tenantId.value() + ":" + cacheName + ":" + version + ":" + key;
    }

    private static void requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be null or blank");
        }
    }
}
