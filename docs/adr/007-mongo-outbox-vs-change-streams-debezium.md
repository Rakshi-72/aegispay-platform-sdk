# ADR 007: MongoDB Transactional Outbox vs Change Streams (Debezium)

- **Status:** Accepted

## Context
Publishing to Kafka immediately after writing to MongoDB creates a dual-write bug: if Kafka is unavailable or a pod crashes between calls, database state and the event stream can diverge.

## Decision
Write domain state and its `outbox_events` document inside the **same MongoDB ACID transaction**. A scheduled relay atomically claims batches using `findOneAndUpdate` (`PENDING -> LEASED` with `leaseUntil`). The relay marks an event `SENT` only after the Kafka producer reports successful broker acknowledgement; a failed or negatively acknowledged send must remain eligible for retry.

The SDK outbox store increments the persisted `attempts` value atomically when recording a publish failure. The terminal `DEAD` transition is derived from that persisted count and the configured maximum-attempt policy, rather than from a relay-local counter. This keeps retry accounting correct across relay restarts and competing workers.

## Alternatives Considered
- **MongoDB Change Streams / Debezium:** Lower publish latency and zero polling load, but adds Debezium Connect cluster operations. Planned as the scale-up path once outbox polling exceeds the database CPU budget (approximately 5k events/sec).

## Consequences
- Delivery is **at least once**, not exactly once. A crash after Kafka accepts an event but before the outbox row is marked `SENT` can cause a duplicate publish.
- Producers must wait for the broker acknowledgement before recording `SENT`; consumers must remain idempotent (for example, via the inbox deduplication key / unique constraint).
- Retry attempts are durable across process restarts. Events that exhaust the configured attempt policy move to `DEAD` and require an explicit operational replay or remediation path.
- SDK outbox retry semantics are shared infrastructure behaviour; service implementations must not replace persisted attempt accounting with an in-memory counter.
