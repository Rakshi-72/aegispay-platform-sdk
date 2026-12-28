# ADR 010: Backward Compatibility & Expand-and-Contract Policy

- **Status:** Accepted

## Context
Merchants integrate once and expect years of stability across REST APIs, Kafka events, gRPC contracts, MongoDB documents, and shared SDK JARs.

## Decision
Enforce the **Expand → Dual-Write → Switch Reads → Deprecate → Contract** cycle across all layers:
- **REST:** URI major versions (`/v1/payments` + `/v2/payments` sharing `PaymentOrchestrator`), `ignoreUnknown = true`, RFC 8594 `Deprecation`, `Sunset`, and `Link` headers via `DeprecationHeaderFilter`, gated by Spectral + `oasdiff`.
- **Kafka/Avro:** Additive optional fields with defaults (`PaymentEventV2`), in-memory upcaster (`PaymentEventV1ToV2Upcaster`), Apicurio `BACKWARD_TRANSITIVE`.
- **gRPC:** Never reuse field numbers (`buf lint` / `buf breaking`).
- **MongoDB:** `schemaVersion` + `$jsonSchema` (`MODERATE`) + read-time `UpcasterChain` (`PaymentV1ToV2DocumentUpcaster`).
- **SDK:** SemVer + opt-in `-Prevapi` (`revapi-maven-plugin:0.15.1`) CI gate.

## Consequences
- Zero coordinated big-bang deployments across polyrepo services or external merchants.
