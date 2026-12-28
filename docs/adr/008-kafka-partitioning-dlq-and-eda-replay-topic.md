# ADR 008: Kafka Partitioning, Retry Ladder, DLQ & Pure-EDA Replay Topic

- **Status:** Accepted

## Context
Merchant webhook endpoints experience outages. Blocking retries inside the main Kafka consumer partition stall healthy tenants (head-of-line blocking), while adding an admin HTTP endpoint to `aegispay-notification-eda-svc` would violate its pure `eda` boundary.

## Decision
1. Partition topics by `tenantId:entityId` to preserve per-entity ordering.
2. Commit Kafka offsets **manually** (`msg.ack()`) only after processing completes.
3. Route retryable failures across delayed topics: `aegis.webhook.retry.1m.v1 -> 10m -> 1h -> aegis.webhook.dlq.v1` (`RetryTopicPolicy`).
4. Replay DLQ items via a dedicated **Kafka command topic** (`aegis.webhook.replay.cmd.v1`) carrying `WebhookReplayCommandV1`, keeping `notification-eda-svc` completely free of inbound business HTTP APIs (enforced by ArchUnit and K8s `NetworkPolicy`).

## Consequences
- Noisy/down merchants never stall unrelated traffic; audit trail records every replay (`WEBHOOK_REPLAY`).
