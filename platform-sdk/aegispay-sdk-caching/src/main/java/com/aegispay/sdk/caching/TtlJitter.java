package com.aegispay.sdk.caching;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Adds bounded random jitter to cache TTLs to prevent synchronized expiration waves (thundering herd).
 */
public final class TtlJitter {

    private TtlJitter() {}

    public static Duration apply(Duration baseTtl, double jitterFraction) {
        Objects.requireNonNull(baseTtl, "baseTtl must not be null");
        if (jitterFraction < 0.0 || jitterFraction > 0.5) {
            throw new IllegalArgumentException("jitterFraction must be between 0.0 and 0.5");
        }
        long baseMillis = baseTtl.toMillis();
        if (baseMillis <= 0 || jitterFraction == 0.0) {
            return baseTtl;
        }
        double factor = 1.0 + ThreadLocalRandom.current().nextDouble(-jitterFraction, jitterFraction);
        return Duration.ofMillis(Math.max(1L, Math.round(baseMillis * factor)));
    }
}
