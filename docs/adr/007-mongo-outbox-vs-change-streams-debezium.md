# ADR 007: MongoDB Transactional Outbox vs Change Streams (Debezium)

- **Status:** Accepted

## Context
Publishing to Kafka immediately after writing to MongoDB creates a dual-write bug: if Kafka is down or the pod crashes between calls, the database and event stream diverge.

## Decision
Write domain state and an `outbox_events` document inside the **same MongoDB ACID transaction**. A scheduled relay claims batches atomically using `findOneAndUpdate` (`PENDING -> LEASED` with `leaseUntil`) and marks `SENT` after broker acknowledgement (`acks=all`, `enable.idempotence=true`).

## Alternatives Considered
- **MongoDB Change Streams / Debezium:** Lower publish latency and zero polling load, but adds Debezium Connect cluster ops. Planned as the scale-up path once outbox polling exceeds database CPU budget (> ~5k events/sec).

## Consequences
- Guaranteed at-least-once publishing; downstream consumers remain idempotent via `InboxDeduplicator` (`E11000`).
