# ADR-001: Domain Selection & `soa` / `eda` / `edsa` Naming Convention

- **Status:** Accepted
- **Date:** 2026-12-25

## Context
AegisPay is designed to exercise real distributed-systems concerns (mTLS, multi-tenancy, ACID accounting, caching, Kafka eventing, strict backward compatibility) while making each service's communication paradigm obvious across code, logs, dashboards, and Kubernetes `NetworkPolicy`.

## Decision
1. Model a **multi-tenant payment & double-entry ledger platform** with 4 bounded-context microservices (database-per-service, zero shared domain entities).
2. Encode each service's integration style directly in its artifact name (`<platform>-<domain>-<arch>-svc`):
   - `soa` — synchronous request/response only (HTTP/REST/gRPC; zero Kafka dependency): `aegispay-risk-soa-svc`
   - `eda` — asynchronous event-driven only (Kafka topics & command replay; no inbound business HTTP endpoints): `aegispay-notification-eda-svc`
   - `edsa` — Event-Driven Service Architecture (hybrid sync HTTP/gRPC + async Kafka): `aegispay-payment-edsa-svc`, `aegispay-ledger-edsa-svc`
3. Prefer `edsa` over `seda` to avoid colliding with Matt Welsh's 2001 thread-pool "Staged Event-Driven Architecture" paper.

## Consequences
- Architecture boundaries are self-documenting and enforceable by **ArchUnit** (Phase 2) and K8s **NetworkPolicy** (Phase 7).
- `aegispay-risk-soa-svc` uses Redis Pub/Sub (not Kafka) for L1 cache invalidation to keep `soa` boundaries pure.
- `aegispay-notification-eda-svc` triggers DLQ replays via a Kafka command topic (`aegis.webhook.replay.cmd.v1`) instead of an HTTP admin endpoint.
