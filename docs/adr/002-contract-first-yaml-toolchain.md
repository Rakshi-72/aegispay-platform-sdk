# ADR-002: Contract-First YAML-to-Java Toolchain

- **Status:** Accepted
- **Date:** 2026-12-25

## Context
Hand-writing matching DTOs across REST APIs, gRPC services, Kafka events, and configs causes drift and accidental breaking changes across microservices and external merchant integrations.

## Decision
Treat YAML/schemas as the single source of truth across 5 layers:
1. **Sync HTTP (OpenAPI 3.1 YAML)** → `quarkus-openapi-generator` (Quarkus stubs/clients) + framework-agnostic DTO JAR; gated by Spectral + `oasdiff`.
2. **Async Events/Commands (AsyncAPI 3.0 + Avro `.avsc`)** → generated immutable event payloads; gated by Apicurio Registry (`BACKWARD_TRANSITIVE`).
3. **Internal RPC (Protobuf v3)** → Quarkus gRPC stubs; gated by `buf lint` + `buf breaking`.
4. **App Config (`application.yaml`)** → SmallRye `@ConfigMapping` interfaces validated fail-fast at startup.
5. **Domain Rules/Templates (YAML)** → Jackson YAML + JSON Schema validator parsed into immutable Java 25 `record`/`sealed` ASTs (no `eval()`).

Generated contract models stay in `adapters/` and map to pure `domain/` records via MapStruct so contract changes never leak into core business logic.

## Consequences
- Zero runtime ambiguity on wire formats; breaking changes fail CI before merge.
- Slight upfront build-plugin setup, offset by eliminating manual DTO duplication.
