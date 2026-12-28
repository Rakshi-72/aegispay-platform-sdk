package com.aegispay.sdk.messaging;

import com.aegispay.sdk.context.ContextHeaders;
import com.aegispay.sdk.core.IdGenerator;
import com.aegispay.sdk.core.RequestContext;
import com.aegispay.sdk.core.TenantId;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.Headers;

/**
 * Serializes and restores {@link RequestContext} across Apache Kafka {@link Headers}.
 */
public final class KafkaContextHeaders {

    private KafkaContextHeaders() {}

    public static void inject(RequestContext requestContext, Headers headers) {
        Objects.requireNonNull(requestContext, "requestContext must not be null");
        Objects.requireNonNull(headers, "headers must not be null");
        set(headers, ContextHeaders.TENANT_ID_INTERNAL, requestContext.tenantId().value());
        set(headers, ContextHeaders.CORRELATION_ID, requestContext.correlationId());
        set(headers, ContextHeaders.REQUEST_ID, requestContext.requestId());
        set(headers, ContextHeaders.ACCEPT_VERSION, requestContext.apiVersion());
        if (requestContext.causationId() != null) {
            set(headers, ContextHeaders.CAUSATION_ID, requestContext.causationId());
        }
    }

    public static RequestContext extract(Headers headers, String fallbackEventId) {
        Objects.requireNonNull(headers, "headers must not be null");
        String tenantIdValue = get(headers, ContextHeaders.TENANT_ID_INTERNAL);
        String correlationId = get(headers, ContextHeaders.CORRELATION_ID);
        String causationId = get(headers, ContextHeaders.CAUSATION_ID);
        String requestId = get(headers, ContextHeaders.REQUEST_ID);
        String apiVersion = get(headers, ContextHeaders.ACCEPT_VERSION);

        if (correlationId == null || correlationId.isBlank()) {
            correlationId = fallbackEventId != null ? fallbackEventId : IdGenerator.newId();
        }
        if (requestId == null || requestId.isBlank()) {
            requestId = IdGenerator.newId();
        }
        return new RequestContext(
                new TenantId(tenantIdValue), correlationId, causationId, requestId, "kafka-consumer", apiVersion, null, Locale.ROOT);
    }

    private static void set(Headers headers, String key, String value) {
        headers.remove(key);
        headers.add(key, value.getBytes(StandardCharsets.UTF_8));
    }

    private static String get(Headers headers, String key) {
        Header lastHeader = headers.lastHeader(key);
        return (lastHeader == null || lastHeader.value() == null)
                ? null
                : new String(lastHeader.value(), StandardCharsets.UTF_8);
    }
}
