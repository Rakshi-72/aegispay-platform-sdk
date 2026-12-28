package com.aegispay.sdk.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.aegispay.sdk.context.RequestContextHolder;
import com.aegispay.sdk.core.RequestContext;
import com.aegispay.sdk.core.TenantId;
import org.junit.jupiter.api.Test;

class ObservabilityTest {

    @Test
    void masksSensitiveTokensEmailsAndCardPans() {
        String raw = "Authorization: Bearer abc.def.ghi key=ap_live_prefix_secret99 card=4111112222334444 email=alice@example.com";
        String masked = SensitiveDataMasker.mask(raw);

        assertFalse(masked.contains("abc.def.ghi"));
        assertFalse(masked.contains("secret99"));
        assertFalse(masked.contains("4111112222334444"));
        assertFalse(masked.contains("alice@example.com"));
        assertEquals(
                "Authorization: Bearer [REDACTED] key=ap_live_[REDACTED] card=411111******4444 email=a***@example.com",
                masked);
    }

    @Test
    void emitsTenantScopedAuditEventFromScopedContext() throws Exception {
        RequestContext ctx = new RequestContext(
                new TenantId("merchant-01"), "corr-9", null, "req-9", "svc-checkout", "v1", null, null);

        AuditLogger.AuditEvent evt = RequestContextHolder.callWith(
                ctx, () -> AuditLogger.record("PAYMENT_AUTHORIZE", "PAYMENT", "pay-1", "SUCCESS"));

        assertEquals("merchant-01", evt.tenantId());
        assertEquals("svc-checkout", evt.principalId());
        assertEquals("corr-9", evt.correlationId());
    }
}
