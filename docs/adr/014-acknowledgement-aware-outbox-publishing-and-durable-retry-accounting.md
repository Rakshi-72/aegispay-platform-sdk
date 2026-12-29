# ADR 014: Acknowledgement-Aware Outbox Publishing and Durable Retry Accounting

- **Status:** Proposed

## Context
An outbox relay must distinguish a successful Kafka publish from merely handing a message to an asynchronous client. Marking an event `SENT` before the broker acknowledges it can lose events when the send later fails. In-memory retry counters also reset on process restart and can produce inconsistent terminal-state decisions.

## Decision
1. The Payment and Ledger outbox relays should await the Kafka send result, including the broker acknowledgement, before changing the persisted outbox state to `SENT`.
2. A negative acknowledgement or send failure must follow the failure path; it must not be treated as successful delivery.
3. The shared SDK outbox store should increment the persisted attempt count atomically for each recorded publish failure.
4. The `DEAD` transition should be based on the updated persisted attempt count and the configured maximum-attempt policy, not on a relay-local attempt number.
5. Delivery remains at-least-once. A process can fail after the broker accepts a record but before MongoDB records `SENT`; consumers therefore need idempotent processing.

## Operational Invariants
- `SENT` means the producer observed successful broker acknowledgement, not just successful invocation of an asynchronous send API.
- Failed sends must leave a durable retryable or terminal state.
- Retry accounting must survive process restarts and concurrent relay instances.
- Replays and duplicate deliveries must be safe for downstream consumers.

## Scope
This ADR proposes the delivery invariant for the shared SDK, Payment service and Ledger service. The SDK retry-accounting change is merged; the acknowledgement-aware Payment and Ledger relay changes remain under review. It does not claim exactly-once delivery or remove the need for consumer-side deduplication.

## Verification
- SDK PR #8 merged with unit tests for persisted attempt increments and the maximum-attempt transition.
- Payment PR #6 and Ledger PR #6 have passing CI but remain unmerged pending review of lease/throughput trade-offs.
