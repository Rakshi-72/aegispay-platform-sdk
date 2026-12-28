package com.aegispay.sdk.caching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aegispay.sdk.core.TenantId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CachingSdkTest {

    @Test
    void buildsTenantIsolatedKeysAndAppliesBoundedJitter() {
        String k1 = CacheKey.of(new TenantId("merchant-a"), "risk-rules", "v1", "active");
        String k2 = CacheKey.of(new TenantId("merchant-b"), "risk-rules", "v1", "active");
        assertEquals("t:merchant-a:risk-rules:v1:active", k1);
        assertNotEquals(k1, k2);

        for (int i = 0; i < 50; i++) {
            Duration d = TtlJitter.apply(Duration.ofSeconds(100), 0.15);
            assertTrue(d.toMillis() >= 85_000 && d.toMillis() <= 115_000);
        }
    }

    @Test
    void coalescesConcurrentStampedeLoadsAndCachesNegatives() throws Exception {
        Map<String, String> backingL2 = new ConcurrentHashMap<>();
        var l2 = new TwoTierCache.DistributedCachePort<String>() {
            @Override public Optional<String> get(String key) { return Optional.ofNullable(backingL2.get(key)); }
            @Override public void put(String key, String value, Duration ttl) { backingL2.put(key, value); }
            @Override public void evict(String key) { backingL2.remove(key); }
        };

        var cache = new TwoTierCache<>(
                100, Duration.ofSeconds(30), Duration.ofSeconds(60), Duration.ofSeconds(10), 0.0, l2, Clock.systemUTC());

        AtomicInteger calls = new AtomicInteger();
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<Optional<String>>> futures = new ArrayList<>();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 20; i++) {
                futures.add(pool.submit(() -> {
                    try {
                        gate.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return cache.getOrLoad("t:a:cfg:v1:k", () -> {
                        calls.incrementAndGet();
                        try { Thread.sleep(30); } catch (InterruptedException ignored) {}
                        return Optional.of("rule-v4");
                    });
                }));
            }
            gate.countDown();
            for (var f : futures) {
                assertEquals(Optional.of("rule-v4"), f.get());
            }
        }
        assertEquals(1, calls.get());

        // Negative caching avoids hammering loader for missing keys
        AtomicInteger missLoads = new AtomicInteger();
        assertTrue(cache.getOrLoad("t:a:cfg:v1:missing", () -> {
            missLoads.incrementAndGet();
            return Optional.empty();
        }).isEmpty());
        assertTrue(cache.getOrLoad("t:a:cfg:v1:missing", () -> {
            missLoads.incrementAndGet();
            return Optional.empty();
        }).isEmpty());
        assertEquals(1, missLoads.get());
    }

    @Test
    void servesStaleValueWhenSoftExpiredAndLoaderFails() {
        Instant[] now = { Instant.parse("2026-12-25T10:00:00Z") };
        Clock mutableClock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now[0]; }
        };

        var cache = new TwoTierCache<String>(
                10, Duration.ofSeconds(10), Duration.ofSeconds(60), Duration.ofSeconds(5), 0.0, null, mutableClock);
        assertEquals(Optional.of("fx-1.08"), cache.getOrLoad("fx:EURUSD", () -> Optional.of("fx-1.08")));

        // Advance past soft TTL (10s) but inside hard TTL (60s)
        now[0] = now[0].plusSeconds(15);
        Optional<String> degraded = cache.getOrLoad("fx:EURUSD", () -> {
            throw new IllegalStateException("FX provider down");
        });
        assertEquals(Optional.of("fx-1.08"), degraded);
    }
}
