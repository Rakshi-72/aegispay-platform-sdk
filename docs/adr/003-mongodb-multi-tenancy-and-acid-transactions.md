# ADR-003: MongoDB Multi-Tenancy, `Decimal128`, and ACID Transactions

- **Status:** Accepted
- **Date:** 2026-12-25

## Context
AegisPay uses **MongoDB 8.0** for persistence across isolated per-service databases (`payments_db`, `risk_db`, `ledger_db`, `webhooks_db`). Unlike PostgreSQL, MongoDB does not provide built-in Row-Level Security (RLS) and requires explicit replica-set configuration for multi-document ACID transactions.

## Decision
1. **Replica Set always:** Local Compose uses single-node `rs0` (lean for dev); production uses a 3-node Replica Set (or sharded cluster) with `writeConcern: MAJORITY` and `readConcern: SNAPSHOT` for money-moving transactions via Quarkus MongoDB Panache `@Transactional` / `Panache.getClientSession()`.
2. **Exact money precision:** Store `Money` exclusively as BSON `Decimal128` + ISO-4217 currency code via a custom codec (never `double`/`float`).
3. **Multi-tenancy strategy (Pooled + Defense-in-Depth):**
   - Every tenant-owned collection prefixes compound indexes with `{ tenantId: 1, ... }`.
   - `aegispay-sdk-persistence-mongo` will provide `TenantScopedCollection<T>` auto-injecting `tenantId` from `RequestContext` (`ScopedValue`) on every read/write/aggregate.
   - ArchUnit forbids direct `MongoCollection` usage outside the SDK persistence module.
4. **Alternatives evaluated:**
   - *DB-per-Tenant:* Strongest isolation, higher connection/index overhead and migration fan-out (reserved for regulated enterprise tier).
   - *Shard-Zone Isolation:* Strong data-residency option at scale; compatible with our `tenantId`-prefixed indexes.

## Consequences
- Financial invariants (outbox + payment, inbox + double-entry journal + account version update) execute atomically with bounded retry on `TransientTransactionError` / `WriteConflict`.
- Schema evolution uses `schemaVersion`, MongoDB `$jsonSchema` (`validationLevel: "moderate"` during Expand phase), read-time upcasters, and Mongock backfills.
