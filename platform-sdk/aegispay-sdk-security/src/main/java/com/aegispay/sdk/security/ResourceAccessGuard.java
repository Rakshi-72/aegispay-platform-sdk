package com.aegispay.sdk.security;

import com.aegispay.sdk.apicompat.ProblemException;
import com.aegispay.sdk.core.ProblemDetail;
import com.aegispay.sdk.core.TenantId;
import java.util.Objects;
import java.util.Set;

/**
 * RBAC permission check (403) and ABAC tenant ownership guard (404 to prevent BOLA/IDOR enumeration).
 */
public final class ResourceAccessGuard {

    private ResourceAccessGuard() {}

    public static void requirePermission(Set<String> grantedPermissions, String requiredPermission, String correlationId) {
        Objects.requireNonNull(requiredPermission, "requiredPermission must not be null");
        if (grantedPermissions == null || !grantedPermissions.contains(requiredPermission)) {
            throw new ProblemException(ProblemDetail.of(
                    403,
                    "Forbidden",
                    "Missing required permission: " + requiredPermission,
                    "ACCESS_DENIED",
                    correlationId));
        }
    }

    public static void requireTenantOwnership(
            TenantId callerTenant,
            TenantId resourceTenant,
            String resourceType,
            String resourceId,
            String correlationId) {
        Objects.requireNonNull(callerTenant, "callerTenant must not be null");
        if (resourceTenant == null || !callerTenant.equals(resourceTenant)) {
            // Deliberately return 404 (not 403) to avoid confirming cross-tenant resource existence.
            throw new ProblemException(ProblemDetail.of(
                    404,
                    resourceType + " not found",
                    "No " + resourceType.toLowerCase(java.util.Locale.ROOT) + " exists for id " + resourceId,
                    "RESOURCE_NOT_FOUND",
                    correlationId));
        }
    }
}
