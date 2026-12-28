# ADR 006: Two-Tier Caching & Redis Pub/Sub Invalidation

- **Status:** Accepted

## Context
`aegispay-risk-soa-svc` must score payments in single-digit milliseconds without hammering MongoDB on every RPC, while remaining a **pure `soa` service with zero Kafka dependency**.

## Decision
Use `TwoTierCache<V>` in `aegispay-sdk-caching`:
- **L1:** Bounded Caffeine cache with soft/hard TTL, jitter (`±15%`), negative caching, and stale-while-revalidate fallback.
- **L2:** Redis with tenant-prefixed versioned keys (`t:{tenantId}:{cache}:{version}:{key}`) + single-flight stampede guard (`ConcurrentHashMap<String, CompletableFuture>`).
- **Invalidation:** Redis Pub/Sub channel (`aegis:risk:rules:invalidate`) evicts L1 across replicas immediately on rule updates.
- **Velocity:** Atomic Redis Lua sorted-set sliding window (`SLIDING_WINDOW_RATE_LIMIT_LUA`).

## Consequences
- Instant cross-pod cache eviction without coupling `risk-soa-svc` to Kafka.
- Pub/Sub is fire-and-forget; bounded L1 hard TTL ensures eventual convergence even if a replica misses a message during a reconnect.
