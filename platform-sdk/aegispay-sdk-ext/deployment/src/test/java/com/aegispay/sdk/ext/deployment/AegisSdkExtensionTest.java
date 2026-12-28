package com.aegispay.sdk.ext.deployment;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.aegispay.sdk.apicompat.ProblemException;
import com.aegispay.sdk.context.ContextHeaders;
import com.aegispay.sdk.context.RequestContextHolder;
import com.aegispay.sdk.core.ProblemDetail;
import com.aegispay.sdk.core.RequestContext;
import com.aegispay.sdk.ext.runtime.WithRequestContext;
import io.quarkus.test.QuarkusExtensionTest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class AegisSdkExtensionTest {

    @RegisterExtension
    static final QuarkusExtensionTest CONFIG = new QuarkusExtensionTest()
            .setArchiveProducer(() -> ShrinkWrap.create(JavaArchive.class)
                    .addClasses(ProbeResource.class, ProbePayload.class))
            .overrideConfigKey("aegis.sdk.arch", "EDSA")
            .overrideConfigKey("aegis.sdk.allow-internal-tenant-header", "true")
            .overrideConfigKey("aegis.sdk.deprecation-enabled", "true")
            .overrideConfigKey("aegis.sdk.deprecation-date", "2026-06-01T00:00:00Z")
            .overrideConfigKey("aegis.sdk.sunset-date", "2027-01-01T00:00:00Z")
            .overrideConfigKey("aegis.sdk.successor-uri", "/v2/probe");

    @Test
    void bindsScopedValueAndEmitsDeprecationHeadersOnV1() {
        given()
                .header(ContextHeaders.TENANT_ID_INTERNAL, "merchant-ext")
                .header(ContextHeaders.CORRELATION_ID, "corr-ext-1")
                .when()
                .get("/v1/probe")
                .then()
                .statusCode(200)
                .header("Deprecation", containsString("@"))
                .header("Sunset", containsString("2027"))
                .header("Link", equalTo("</v2/probe>; rel=\"successor-version\""))
                .body("tenant", equalTo("merchant-ext"))
                .body("correlation", equalTo("corr-ext-1"))
                .body("version", equalTo("v1"));

        assertFalse(RequestContextHolder.currentOptional().isPresent());
    }

    @Test
    void mapsProblemExceptionToRfc9457AndIgnoresUnknownJsonFields() {
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .header(ContextHeaders.TENANT_ID_INTERNAL, "merchant-ext")
                .body("{\"name\":\"alice\",\"futureField\":123}")
                .when()
                .post("/v2/probe/echo")
                .then()
                .statusCode(200)
                .body(equalTo("alice"));

        given()
                .header(ContextHeaders.TENANT_ID_INTERNAL, "merchant-ext")
                .header(ContextHeaders.CORRELATION_ID, "corr-err-1")
                .when()
                .get("/v1/probe/fail")
                .then()
                .statusCode(409)
                .contentType(containsString("application/problem+json"))
                .body("errorCode", equalTo("IDEMPOTENCY_CONFLICT"))
                .body("correlationId", equalTo("corr-err-1"));

        // Even when internal header mode is enabled, missing tenant header must NOT default to "default-dev"
        given()
                .when()
                .get("/v1/probe")
                .then()
                .statusCode(401)
                .body("errorCode", equalTo("AUTHENTICATION_REQUIRED"));
    }

    public record ProbePayload(String name) {}

    public record ContextView(String tenant, String correlation, String version) {}

    @Path("/")
    @WithRequestContext
    public static class ProbeResource {

        @GET
        @Path("/v1/probe")
        @Produces(MediaType.APPLICATION_JSON)
        public ContextView probe() {
            RequestContext ctx = RequestContextHolder.current();
            return new ContextView(ctx.tenantId().value(), ctx.correlationId(), ctx.apiVersion());
        }

        @POST
        @Path("/v2/probe/echo")
        @Consumes(MediaType.APPLICATION_JSON)
        @Produces(MediaType.TEXT_PLAIN)
        public String echo(ProbePayload payload) {
            return payload.name();
        }

        @GET
        @Path("/v1/probe/fail")
        @Produces(MediaType.APPLICATION_JSON)
        public String fail() {
            String corr = RequestContextHolder.current().correlationId();
            throw new ProblemException(ProblemDetail.of(
                    409, "Conflict", "Duplicate request", "IDEMPOTENCY_CONFLICT", corr));
        }
    }
}
