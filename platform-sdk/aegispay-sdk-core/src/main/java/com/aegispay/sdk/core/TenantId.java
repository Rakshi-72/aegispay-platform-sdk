package com.aegispay.sdk.core;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Validated tenant identifier. Always sourced from verified auth identity, never raw client headers.
 */
public record TenantId(String value) {
    private static final Pattern VALID = Pattern.compile("^[a-z0-9][a-z0-9_-]{1,62}[a-z0-9]$");

    public TenantId {
        Objects.requireNonNull(value, "tenantId must not be null");
        if (!VALID.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "tenantId must match " + VALID.pattern() + ", got: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
