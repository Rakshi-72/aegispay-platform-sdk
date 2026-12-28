package com.aegispay.sdk.resilience;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ResilienceSdkTest {

    @Test
    void computesBoundedJitteredExponentialBackoff() {
        for (int i = 0; i < 20; i++) {
            Duration d = RetryBackoff.nextDelay(3, Duration.ofMillis(50), Duration.ofMillis(500));
            assertTrue(d.toMillis() >= 1 && d.toMillis() <= 200);
        }
    }

    @Test
    void formatsRetryAfterHeadersWhenRateLimited() {
        var blocked = new RateLimitDecision(false, 6, 5, Duration.ofMillis(1200));
        var headers = blocked.toHeaders();
        assertEquals("5", headers.get("X-RateLimit-Limit"));
        assertEquals("0", headers.get("X-RateLimit-Remaining"));
        assertEquals("2", headers.get("Retry-After"));
    }
}
