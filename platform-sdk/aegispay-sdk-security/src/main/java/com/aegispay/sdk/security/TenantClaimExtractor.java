package com.aegispay.sdk.security;

import com.aegispay.sdk.core.TenantId;
import java.util.Map;

/**
 * Extracts and validates {@link TenantId} strictly from verified JWT claims ({@code tid}).
 * Fail-closed: never falls back to client-supplied headers.
 */
public final class TenantClaimExtractor {
    public static final String TENANT_CLAIM = "tid";

    private TenantClaimExtractor() {}

    public static TenantId extract(Map<String, ?> verifiedClaims) {
        if (verifiedClaims == null) {
            throw new SecurityException("Missing verified JWT claims");
        }
        Object rawTenantClaim = verifiedClaims.get(TENANT_CLAIM);
        if (!(rawTenantClaim instanceof String tenantClaimValue) || tenantClaimValue.isBlank()) {
            throw new SecurityException("Verified JWT missing required string claim: " + TENANT_CLAIM);
        }
        try {
            return new TenantId(tenantClaimValue);
        } catch (IllegalArgumentException invalidTenantException) {
            throw new SecurityException(
                    "Invalid tenant claim '" + TENANT_CLAIM + "': " + invalidTenantException.getMessage(),
                    invalidTenantException);
        }
    }
}
