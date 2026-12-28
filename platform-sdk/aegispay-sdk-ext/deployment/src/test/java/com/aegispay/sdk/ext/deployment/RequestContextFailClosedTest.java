package com.aegispay.sdk.ext.deployment;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import com.aegispay.sdk.context.ContextHeaders;
import com.aegispay.sdk.context.RequestContextHolder;
import com.aegispay.sdk.core.RequestContext;
import com.aegispay.sdk.ext.runtime.WithRequestContext;
import io.quarkus.test.QuarkusExtensionTest;
import jakarta.annotation.Priority;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;
import java.security.Principal;
import java.util.Map;
import java.util.Set;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/**
 * Verifies fail-closed authentication behavior when {@code aegis.sdk.allow-internal-tenant-header}
 * keeps its secure default ({@code false}).
 */
class RequestContextFailClosedTest {

    @RegisterExtension
    static final QuarkusExtensionTest CONFIG = new QuarkusExtensionTest()
            .setArchiveProducer(() -> ShrinkWrap.create(JavaArchive.class)
                    .addClasses(SecureProbeResource.class, TestJwtFilter.class, FakeJwtPrincipal.class))
            .overrideConfigKey("aegis.sdk.arch", "EDSA");

    @Test
    void rejectsSpoofedHeaderAndTrustsOnlyVerifiedTenantClaim() {
        // 1. No verified principal -> 401 even if client spoofs X-Aegis-Tenant-Id
        given()
                .header(ContextHeaders.TENANT_ID_INTERNAL, "evil-tenant")
                .when()
                .get("/v1/secure")
                .then()
                .statusCode(401)
                .body("errorCode", equalTo("AUTHENTICATION_REQUIRED"));

        // 2. Verified principal with tid=merchant-jwt -> ignores spoofed X-Aegis-Tenant-Id
        given()
                .header("X-Test-Jwt-Mode", "valid")
                .header(ContextHeaders.TENANT_ID_INTERNAL, "evil-tenant")
                .when()
                .get("/v1/secure")
                .then()
                .statusCode(200)
                .body("tenant", equalTo("merchant-jwt"))
                .body("principal", equalTo("m2m-merchant-client"));

        // 3. Verified principal missing tid claim -> fail-closed 401
        given()
                .header("X-Test-Jwt-Mode", "missing-tid")
                .header(ContextHeaders.TENANT_ID_INTERNAL, "evil-tenant")
                .when()
                .get("/v1/secure")
                .then()
                .statusCode(401)
                .body("errorCode", equalTo("INVALID_TENANT_CLAIM"));
    }

    public record IdentityView(String tenant, String principal) {}

    public static class FakeJwtPrincipal implements Principal {
        private final String name;
        private final Map<String, Object> claims;

        public FakeJwtPrincipal(String name, Map<String, Object> claims) {
            this.name = name;
            this.claims = claims;
        }

        @Override
        public String getName() {
            return name;
        }

        public Set<String> getClaimNames() {
            return claims.keySet();
        }

        public Object getClaim(String key) {
            return claims.get(key);
        }
    }

    @Provider
    @Priority(Priorities.AUTHENTICATION)
    public static class TestJwtFilter implements ContainerRequestFilter {
        @Override
        public void filter(ContainerRequestContext ctx) {
            String mode = ctx.getHeaderString("X-Test-Jwt-Mode");
            if (mode == null) {
                return;
            }
            Principal p = "valid".equals(mode)
                    ? new FakeJwtPrincipal("m2m-merchant-client", Map.of("tid", "merchant-jwt"))
                    : new FakeJwtPrincipal("m2m-no-tid", Map.of("sub", "m2m-no-tid"));
            ctx.setSecurityContext(new SecurityContext() {
                @Override
                public Principal getUserPrincipal() {
                    return p;
                }

                @Override
                public boolean isUserInRole(String role) {
                    return false;
                }

                @Override
                public boolean isSecure() {
                    return true;
                }

                @Override
                public String getAuthenticationScheme() {
                    return "Bearer";
                }
            });
        }
    }

    @Path("/v1/secure")
    @WithRequestContext
    public static class SecureProbeResource {
        @GET
        @Produces(MediaType.APPLICATION_JSON)
        public IdentityView whoAmI() {
            RequestContext ctx = RequestContextHolder.current();
            return new IdentityView(ctx.tenantId().value(), ctx.principalId());
        }
    }
}
