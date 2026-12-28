package com.aegispay.sdk.ext.runtime;

import com.aegispay.sdk.apicompat.ApiVersionResolver;
import com.aegispay.sdk.context.ContextHeaders;
import com.aegispay.sdk.core.IdGenerator;
import com.aegispay.sdk.core.ProblemDetail;
import com.aegispay.sdk.core.RequestContext;
import com.aegispay.sdk.core.TenantId;
import com.aegispay.sdk.security.TenantClaimExtractor;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;
import java.lang.reflect.Method;
import java.security.Principal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Extracts verified tenant identity, principal, correlation, version, and idempotency headers into
 * {@link RequestContextCarrier}. Fail-closed by default: rejects requests without a verified JWT
 * {@code tid} claim unless {@code aegis.sdk.allow-internal-tenant-header=true} is explicitly enabled.
 */
@Provider
@jakarta.annotation.Priority(Priorities.AUTHENTICATION + 100)
public class RequestContextHttpFilter implements ContainerRequestFilter {
    private static final String PROBLEM_JSON = "application/problem+json";

    @Inject
    RequestContextCarrier carrier;

    @Inject
    AegisSdkConfig config;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        String correlationId = firstNonBlank(requestContext.getHeaderString(ContextHeaders.CORRELATION_ID), IdGenerator.newId());
        String requestId = firstNonBlank(requestContext.getHeaderString(ContextHeaders.REQUEST_ID), IdGenerator.newId());
        String causationId = blankToNull(requestContext.getHeaderString(ContextHeaders.CAUSATION_ID));
        String idempotencyKey = blankToNull(requestContext.getHeaderString(ContextHeaders.IDEMPOTENCY_KEY));
        String rawPath = requestContext.getUriInfo().getPath();
        String path = rawPath.startsWith("/") ? rawPath : "/" + rawPath;
        String apiVersion = ApiVersionResolver.resolve(path, requestContext.getHeaderString(ContextHeaders.ACCEPT_VERSION));

        SecurityContext securityContext = requestContext.getSecurityContext();
        Principal principal = securityContext == null ? null : securityContext.getUserPrincipal();

        final TenantId tenantId;
        final String principalId;
        if (principal != null) {
            Map<String, Object> claimsByName = extractJwtClaims(principal);
            try {
                // Always trust the verified token's `tid` claim — ignore client X-Aegis-Tenant-Id headers.
                tenantId = TenantClaimExtractor.extract(claimsByName);
            } catch (SecurityException securityException) {
                abort(requestContext, ProblemDetail.of(
                        401, "Invalid tenant claim", securityException.getMessage(), "INVALID_TENANT_CLAIM", correlationId));
                return;
            }
            principalId = firstNonBlank(principal.getName(), "authenticated");
        } else if (config.allowInternalTenantHeader()) {
            String internalTenantHeader = blankToNull(requestContext.getHeaderString(ContextHeaders.TENANT_ID_INTERNAL));
            if (internalTenantHeader == null) {
                abort(requestContext, ProblemDetail.of(
                        401,
                        "Tenant identity required",
                        "Missing verified JWT principal and " + ContextHeaders.TENANT_ID_INTERNAL + " header",
                        "AUTHENTICATION_REQUIRED",
                        correlationId));
                return;
            }
            try {
                tenantId = new TenantId(internalTenantHeader);
            } catch (IllegalArgumentException invalidTenantException) {
                abort(requestContext, ProblemDetail.of(
                        400, "Invalid tenant identifier", invalidTenantException.getMessage(), "INVALID_TENANT_ID", correlationId));
                return;
            }
            principalId = "internal-header-trusted";
        } else {
            abort(requestContext, ProblemDetail.of(
                    401,
                    "Authentication required",
                    "A verified JWT with a valid 'tid' claim is required",
                    "AUTHENTICATION_REQUIRED",
                    correlationId));
            return;
        }

        carrier.set(new RequestContext(
                tenantId,
                correlationId,
                causationId,
                requestId,
                principalId,
                apiVersion,
                idempotencyKey,
                Locale.ROOT));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> extractJwtClaims(Principal principal) {
        if (principal instanceof Map<?, ?> claimsMap) {
            return (Map<String, Object>) claimsMap;
        }
        try {
            // Supports Eclipse MicroProfile JsonWebToken without adding a mandatory OIDC/JWT runtime dependency.
            Method getClaimNames = principal.getClass().getMethod("getClaimNames");
            Method getClaim = principal.getClass().getMethod("getClaim", String.class);
            Object claimNamesObject = getClaimNames.invoke(principal);
            if (claimNamesObject instanceof Set<?> claimNames) {
                Map<String, Object> claimsByName = new HashMap<>();
                for (Object claimNameObject : claimNames) {
                    if (claimNameObject instanceof String claimName) {
                        claimsByName.put(claimName, getClaim.invoke(principal, claimName));
                    }
                }
                return claimsByName;
            }
        } catch (ReflectiveOperationException ignored) {
            // Principal does not expose JWT claims; TenantClaimExtractor will fail closed below.
        }
        return Map.of();
    }

    private static void abort(ContainerRequestContext requestContext, ProblemDetail problem) {
        requestContext.abortWith(Response.status(problem.status())
                .type(PROBLEM_JSON)
                .entity(problem)
                .build());
    }

    private static String firstNonBlank(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
