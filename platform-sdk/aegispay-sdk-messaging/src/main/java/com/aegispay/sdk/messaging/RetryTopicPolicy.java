package com.aegispay.sdk.messaging;

import java.time.Duration;

/**
 * Deterministic delayed-retry topic ladder terminating at DLQ.
 */
public final class RetryTopicPolicy {
    public static final String RETRY_1M = "aegis.webhook.retry.1m.v1";
    public static final String RETRY_10M = "aegis.webhook.retry.10m.v1";
    public static final String RETRY_1H = "aegis.webhook.retry.1h.v1";
    public static final String DLQ = "aegis.webhook.dlq.v1";

    public record Route(String topic, Duration delay, boolean deadLetter) {}

    private RetryTopicPolicy() {}

    public static Route nextRoute(int failedAttempt) {
        return switch (failedAttempt) {
            case 1 -> new Route(RETRY_1M, Duration.ofMinutes(1), false);
            case 2 -> new Route(RETRY_10M, Duration.ofMinutes(10), false);
            case 3 -> new Route(RETRY_1H, Duration.ofHours(1), false);
            default -> new Route(DLQ, Duration.ZERO, true);
        };
    }
}
