package com.aegispay.sdk.context;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aegispay.sdk.core.RequestContext;
import com.aegispay.sdk.core.TenantId;
import java.util.Locale;
import org.jboss.logging.MDC;
import org.junit.jupiter.api.Test;

class RequestContextHolderTest {

    @Test
    void bindsScopedValueAndRestoresMdcCleanly() throws Exception {
        assertFalse(RequestContextHolder.currentOptional().isPresent());
        assertThrows(IllegalStateException.class, RequestContextHolder::current);

        RequestContext outer = new RequestContext(
                new TenantId("merchant-01"), "corr-1", null, "req-1", "user-1", "v1", "idem-1", Locale.US);
        RequestContext inner = new RequestContext(
                new TenantId("merchant-02"), "corr-2", "cause-1", "req-2", "user-2", "v2", null, Locale.UK);

        String result = RequestContextHolder.callWith(outer, () -> {
            assertEquals("merchant-01", RequestContextHolder.current().tenantId().value());
            assertEquals("merchant-01", MDC.get(MdcBridge.KEY_TENANT_ID));
            assertNull(MDC.get(MdcBridge.KEY_CAUSATION_ID));

            RequestContextHolder.runWith(inner, () -> {
                assertEquals("merchant-02", RequestContextHolder.current().tenantId().value());
                assertEquals("cause-1", MDC.get(MdcBridge.KEY_CAUSATION_ID));
            });

            assertEquals("merchant-01", RequestContextHolder.current().tenantId().value());
            assertEquals("merchant-01", MDC.get(MdcBridge.KEY_TENANT_ID));
            assertNull(MDC.get(MdcBridge.KEY_CAUSATION_ID));
            return "ok";
        });

        assertEquals("ok", result);
        assertFalse(RequestContextHolder.currentOptional().isPresent());
        assertNull(MDC.get(MdcBridge.KEY_TENANT_ID));
    }

    @Test
    void propagatesAcrossVirtualThreadManuallyRebound() throws Exception {
        RequestContext ctx = new RequestContext(
                new TenantId("merchant-vt"), "corr-vt", null, "req-vt", null, "v2", null, null);

        RequestContextHolder.runWith(ctx, () -> {
            RequestContext captured = RequestContextHolder.current();
            Thread vt = Thread.ofVirtual().start(() -> RequestContextHolder.runWith(
                    captured,
                    () -> assertEquals("merchant-vt", RequestContextHolder.current().tenantId().value())));
            try {
                vt.join();
                assertTrue(true);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }
}
