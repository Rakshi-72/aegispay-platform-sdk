# AegisPay Platform Contracts

Single source of truth for OpenAPI 3.1, AsyncAPI 3.1, Avro `.avsc`, and Protobuf v3 contracts.

## Contract and delivery semantics
- OpenAPI, AsyncAPI, Avro and Protobuf files define the externally visible API and event shapes.
- The transactional outbox delivery guarantees and retry-state model are documented in [ADR 007](../docs/adr/007-mongo-outbox-vs-change-streams-debezium.md) and [ADR 014](../docs/adr/014-acknowledgement-aware-outbox-publishing-and-durable-retry-accounting.md).
- Risk service Redis velocity-limiter disabled-mode behaviour is documented in [ADR 015](../docs/adr/015-risk-redis-disabled-explicit-failure.md).
- Kafka event delivery is at-least-once. Consumers must be idempotent; the AsyncAPI descriptions do not imply exactly-once processing.

## Validation
Requires `aegispay-platform-bom` installed locally (`mvn install`).

```powershell
spectral.cmd lint --ruleset .spectral.yaml openapi/*.yaml asyncapi/*.yaml
buf lint proto
mvn -B -ntp clean install
```
