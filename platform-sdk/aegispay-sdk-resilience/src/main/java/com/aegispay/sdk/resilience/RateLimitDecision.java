package com.aegispay.sdk.resilience;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Outcome of a rate-limit or velocity check with RFC-friendly response header formatting.
 */
public record RateLimitDecision(boolean allowed, long currentCount, long limit, Duration retryAfter) {

    public Map<String, String> toHeaders() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("X-RateLimit-Limit", String.valueOf(limit));
        headers.put("X-RateLimit-Remaining", String.valueOf(Math.max(0L, limit - currentCount)));
        if (!allowed && retryAfter != null && !retryAfter.isNegative()) {
            long seconds = Math.max(1L, (retryAfter.toMillis() + 999L) / 1000L);
            headers.put("Retry-After", String.valueOf(seconds));
        }
        return Map.copyOf(headers);
    }
}
