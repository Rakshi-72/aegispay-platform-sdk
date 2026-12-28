package com.aegispay.sdk.context;

import com.aegispay.sdk.core.RequestContext;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.jboss.logging.MDC;

/**
 * Auto-closeable bridge syncing {@link RequestContext} fields to JBoss/SLF4J MDC
 * for structured JSON logs and restoring prior MDC entries cleanly on exit.
 */
public final class MdcBridge implements AutoCloseable {
    public static final String KEY_TENANT_ID = "tenant_id";
    public static final String KEY_CORRELATION_ID = "correlation_id";
    public static final String KEY_CAUSATION_ID = "causation_id";
    public static final String KEY_REQUEST_ID = "request_id";
    public static final String KEY_API_VERSION = "api_version";

    private final Map<String, Object> previousValues;

    private MdcBridge(Map<String, Object> previousValues) {
        this.previousValues = previousValues;
    }

    public static MdcBridge open(RequestContext context) {
        Objects.requireNonNull(context, "context must not be null");
        Map<String, Object> currentMap = MDC.getMap();
        Map<String, Object> snapshot = currentMap == null ? null : new HashMap<>(currentMap);
        MDC.put(KEY_TENANT_ID, context.tenantId().value());
        MDC.put(KEY_CORRELATION_ID, context.correlationId());
        MDC.put(KEY_REQUEST_ID, context.requestId());
        MDC.put(KEY_API_VERSION, context.apiVersion());
        if (context.causationId() != null) {
            MDC.put(KEY_CAUSATION_ID, context.causationId());
        } else {
            MDC.remove(KEY_CAUSATION_ID);
        }
        return new MdcBridge(snapshot);
    }

    @Override
    public void close() {
        restore(KEY_TENANT_ID);
        restore(KEY_CORRELATION_ID);
        restore(KEY_CAUSATION_ID);
        restore(KEY_REQUEST_ID);
        restore(KEY_API_VERSION);
    }

    private void restore(String key) {
        Object previousValue = previousValues == null ? null : previousValues.get(key);
        if (previousValue == null) {
            MDC.remove(key);
        } else {
            MDC.put(key, previousValue);
        }
    }
}
