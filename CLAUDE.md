# AegisPay Coding Guidelines

Derived from `multica-ai/andrej-karpathy-skills` and adapted for this Java 25 / Quarkus / MongoDB / Kafka monorepo.

## 1. Think Before Coding
- State assumptions explicitly before implementing non-trivial changes.
- Surface trade-offs and alternatives when ambiguity exists; do not pick silently.
- Push back if a simpler design solves the requirement cleanly.

## 2. Simplicity First
- Write the minimum code needed for the current milestone. No empty placeholder modules, no speculative abstractions, no unused config toggles.
- Prefer pure Java 25 (`record`, `sealed interface`, pattern matching) over reflection or heavy helper frameworks.
- Keep `domain/` packages free of Quarkus, MongoDB/BSON, Kafka, Jackson, and generated YAML DTO imports.

## 3. Surgical Changes
- Touch only the files required for the active phase or task.
- Do not drive-by refactor unrelated modules, comments, or formatting.
- Enforce strict architectural boundaries:
  - `*-soa-svc`: synchronous HTTP/REST/gRPC only (zero Kafka dependencies).
  - `*-eda-svc`: async Kafka events & command topics only (zero inbound business HTTP endpoints).
  - `*-edsa-svc`: hybrid sync HTTP/gRPC + async Kafka.
  - `aegispay-sdk-core`: zero runtime framework dependencies.

## 4. Goal-Driven Execution
- Define concrete verification before declaring a task done (`mvn verify`, contract diff checks, Testcontainers assertions).
- Never use `double`/`float` for money (always `Money` / `BigDecimal` / MongoDB `Decimal128`).
- Never access raw `MongoCollection` outside `aegispay-sdk-persistence-mongo` once introduced.
- Never trust `tenantId` from raw client headers — always derive it from verified auth identity.
- Always update `D:\coding\aegispay-specs\data\catalog.js` (and SVG diagrams in `index.html` / `kafka.html` if topology changes) whenever APIs, Kafka topics, MongoDB collections, SDK modules, security settings, or deploy config change.
