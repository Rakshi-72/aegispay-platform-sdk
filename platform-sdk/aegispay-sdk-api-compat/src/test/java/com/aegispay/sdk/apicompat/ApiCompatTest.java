package com.aegispay.sdk.apicompat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aegispay.sdk.core.ProblemDetail;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ApiCompatTest {

    @Test
    void formatsRfc8594DeprecationAndSunsetHeaders() {
        DeprecationPolicy policy = new DeprecationPolicy(
                Instant.parse("2026-06-01T00:00:00Z"),
                Instant.parse("2027-01-01T00:00:00Z"),
                "/v2/payments");
        var headers = policy.toHeaders();
        assertTrue(headers.get("Deprecation").startsWith("@"));
        assertTrue(headers.get("Sunset").contains("2027"));
        assertEquals("</v2/payments>; rel=\"successor-version\"", headers.get("Link"));

        assertThrows(IllegalArgumentException.class, () -> new DeprecationPolicy(
                Instant.parse("2027-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"),
                "/v2/payments"));
    }

    @Test
    void resolvesVersionFromUriThenHeaderThenDefault() {
        assertEquals("v2", ApiVersionResolver.resolve("/v2/payments", "v1"));
        assertEquals("v2", ApiVersionResolver.resolve("/payments", "v2"));
        assertEquals("v1", ApiVersionResolver.resolve("/payments", "invalid"));
    }

    @Test
    void exposesProblemDetailFromProblemException() {
        ProblemDetail detail = ProblemDetail.of(409, "Conflict", "Key in flight", "IDEMPOTENCY_IN_FLIGHT", "corr-1");
        ProblemException ex = new ProblemException(detail);
        assertEquals(409, ex.problem().status());
    }
}
