package com.aegispay.sdk.resilience;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Exponential backoff with full jitter for transient retries.
 */
public final class RetryBackoff {

    private RetryBackoff() {}

    public static Duration nextDelay(int attempt, Duration base, Duration max) {
        if (attempt < 1) {
            throw new IllegalArgumentException("attempt must be >= 1");
        }
        long maxDelayMillis = Math.min(max.toMillis(), base.toMillis() * (1L << Math.min(attempt - 1, 20)));
        if (maxDelayMillis <= 1) {
            return Duration.ofMillis(Math.max(1, maxDelayMillis));
        }
        return Duration.ofMillis(ThreadLocalRandom.current().nextLong(1, maxDelayMillis + 1));
    }
}
