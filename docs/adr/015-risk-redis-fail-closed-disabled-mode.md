# ADR 015: Fail-Closed Behaviour When Redis Velocity Limiting Is Disabled

- **Status:** Accepted

## Context
The Risk service uses Redis-backed velocity state to enforce attempt limits. Returning a synthetic count when Redis is disabled can make the limiter appear healthy while bypassing the configured velocity rule. Initializing Redis command groups when the feature is disabled can also cause unnecessary startup coupling to an unavailable data source.

## Decision
1. When Redis velocity limiting is disabled, the Redis adapter does not initialize Redis command groups.
2. A request that requires Redis-backed velocity state must fail explicitly when that capability is disabled; the adapter must not return a fabricated attempt count.
3. The caller's configured risk failure policy is responsible for deciding whether the resulting failure is fail-open or fail-closed. The adapter itself must not silently weaken the velocity rule.
4. The disabled-feature path must be covered by a unit test that does not require a live Redis instance.

## Consequences
- Redis-disabled operation is explicit and observable instead of silently simulating a successful low attempt count.
- Operators must configure the Risk service's failure policy deliberately; this ADR does not prescribe a universal fail-open or fail-closed business policy.
- Re-enabling Redis-backed velocity checks requires valid Redis connectivity and configuration before traffic relies on the limiter.
