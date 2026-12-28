package com.aegispay.sdk.caching;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Two-tier cache (L1 Caffeine + optional L2 distributed store) featuring:
 * single-flight stampede guard, negative caching, TTL jitter, and stale-while-revalidate metadata.
 */
public final class TwoTierCache<V> {

    public interface DistributedCachePort<V> {
        Optional<V> get(String key);

        void put(String key, V value, Duration ttl);

        void evict(String key);
    }

    private record Entry<V>(V value, boolean isAbsent, Instant softExpiry, Instant hardExpiry) {
        boolean isHardExpired(Instant now) {
            return !now.isBefore(hardExpiry);
        }

        boolean isSoftExpired(Instant now) {
            return !now.isBefore(softExpiry);
        }
    }

    private final Cache<String, Entry<V>> localCache;
    private final DistributedCachePort<V> distributedCache;
    private final Duration softTtl;
    private final Duration hardTtl;
    private final Duration negativeTtl;
    private final double jitterFraction;
    private final Clock clock;
    private final ConcurrentHashMap<String, CompletableFuture<Optional<V>>> inFlightLoads = new ConcurrentHashMap<>();

    public TwoTierCache(
            long l1MaxSize,
            Duration softTtl,
            Duration hardTtl,
            Duration negativeTtl,
            double jitterFraction,
            DistributedCachePort<V> distributedCache,
            Clock clock) {
        if (hardTtl.compareTo(softTtl) < 0) {
            throw new IllegalArgumentException("hardTtl must be >= softTtl");
        }
        this.softTtl = Objects.requireNonNull(softTtl, "softTtl must not be null");
        this.hardTtl = Objects.requireNonNull(hardTtl, "hardTtl must not be null");
        this.negativeTtl = Objects.requireNonNull(negativeTtl, "negativeTtl must not be null");
        this.jitterFraction = jitterFraction;
        this.distributedCache = distributedCache;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.localCache = Caffeine.newBuilder()
                .maximumSize(l1MaxSize)
                .expireAfterWrite(hardTtl)
                .recordStats()
                .build();
    }

    public Optional<V> getOrLoad(String key, Supplier<Optional<V>> loader) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(loader, "loader must not be null");

        Instant now = clock.instant();
        Entry<V> cachedEntry = localCache.getIfPresent(key);
        if (cachedEntry != null && !cachedEntry.isHardExpired(now)) {
            if (!cachedEntry.isAbsent() && cachedEntry.isSoftExpired(now)) {
                try {
                    return loadSingleFlight(key, loader);
                } catch (RuntimeException runtimeException) {
                    // Stale-while-revalidate fallback during transient source outage
                    return Optional.of(cachedEntry.value());
                }
            }
            return cachedEntry.isAbsent() ? Optional.empty() : Optional.of(cachedEntry.value());
        }
        return loadSingleFlight(key, loader);
    }

    public void put(String key, V value) {
        Objects.requireNonNull(value, "value must not be null");
        storeBoth(key, value);
    }

    public void evictLocal(String key) {
        localCache.invalidate(key);
    }

    public void evictAll(String key) {
        localCache.invalidate(key);
        if (distributedCache != null) {
            distributedCache.evict(key);
        }
    }

    public long l1HitCount() {
        return localCache.stats().hitCount();
    }

    private Optional<V> loadSingleFlight(String key, Supplier<Optional<V>> loader) {
        CompletableFuture<Optional<V>> newLoadFuture = new CompletableFuture<>();
        CompletableFuture<Optional<V>> existingLoadFuture = inFlightLoads.putIfAbsent(key, newLoadFuture);
        if (existingLoadFuture != null) {
            return existingLoadFuture.join();
        }
        try {
            if (distributedCache != null) {
                Optional<V> distributedHit = distributedCache.get(key);
                if (distributedHit.isPresent()) {
                    storeLocal(key, distributedHit.get(), false);
                    newLoadFuture.complete(distributedHit);
                    return distributedHit;
                }
            }
            Optional<V> loadedValue = loader.get();
            if (loadedValue.isPresent()) {
                storeBoth(key, loadedValue.get());
            } else {
                storeLocal(key, null, true);
            }
            newLoadFuture.complete(loadedValue);
            return loadedValue;
        } catch (RuntimeException runtimeException) {
            newLoadFuture.completeExceptionally(runtimeException);
            throw runtimeException;
        } finally {
            inFlightLoads.remove(key, newLoadFuture);
        }
    }

    private void storeBoth(String key, V value) {
        storeLocal(key, value, false);
        if (distributedCache != null) {
            distributedCache.put(key, value, TtlJitter.apply(hardTtl, jitterFraction));
        }
    }

    private void storeLocal(String key, V value, boolean isAbsent) {
        Instant now = clock.instant();
        Duration effectiveSoftTtl = isAbsent ? negativeTtl : TtlJitter.apply(softTtl, jitterFraction);
        Duration effectiveHardTtl = isAbsent ? negativeTtl : TtlJitter.apply(hardTtl, jitterFraction);
        localCache.put(key, new Entry<>(value, isAbsent, now.plus(effectiveSoftTtl), now.plus(effectiveHardTtl)));
    }
}
