# ADR 013: External PII Vault, Envelope Encryption, Blind Indexing & Crypto-Shredding

- **Status:** Accepted
- **Date:** 2026-12-28

## Context
Core AegisPay services (`payment-edsa-svc`, `ledger-edsa-svc`, `risk-soa-svc`, `notification-eda-svc`) currently store and propagate only an opaque `customerId` string, with no raw customer PII (names, emails, phones, addresses, government IDs, or card PANs) yet persisted in MongoDB, Kafka, Redis, or logs.

Storing raw customer PII inside core transactional databases or event streams creates severe risks:
1. Widens PCI-DSS and privacy-compliance audit scope to every microservice, Kafka topic, Redis cache, and log pipeline.
2. Makes GDPR right-to-erasure impractical once data replicates into immutable MongoDB backups, Kafka logs, or webhook delivery archives (`webhooks_db.webhook_deliveries`).
3. Increases blast radius if any single service or downstream analytics consumer is compromised.

## Decision
1. **Zero raw PII in core DBs, Kafka, Redis, or logs:**
   - Core services store and propagate only opaque surrogate tokens (`pii_tok_<id>`).
   - For zero-break v1 backward compatibility, the existing `customerId` wire field in OpenAPI v1/v2, Avro `PaymentEventV1`/`PaymentEventV2`, and gRPC `ScorePaymentRequest` carries the vault token.
2. **SDK port + isolated self-hosted vault (`PiiVaultPort` + `aegispay-pii-vault-soa-svc`):**
   - `aegispay-sdk-security` exposes `PiiToken`, `PiiVaultPort`, `BlindIndexService`, `KeyWrapper`, and `EnvelopeEncryptor` so core services depend only on a swappable interface (self-hosted vault today; Skyflow, HashiCorp Vault Transit, or cloud KMS tomorrow).
   - A dedicated `aegispay-pii-vault-soa-svc` (next phase) will run inside an isolated Kubernetes namespace (`aegispay-pii-zone`) with its own `pii_vault_db`, `aegis.sdk.arch=SOA` (zero Kafka on classpath enforced by `AegisSdkProcessor` and ArchUnit), zero Redis caching, strict default-deny `NetworkPolicy`, and TLS 1.3 mTLS (`reload-period: 30s`).
3. **Envelope encryption & crypto-shredding:**
   - Each tokenized value is encrypted with a random 256-bit Data Encryption Key (DEK) using `AES/GCM/NoPadding` (random 96-bit IV, 128-bit authentication tag) and Additional Authenticated Data (AAD) bound to `{tenantId}:{token}:{fieldName}` so ciphertext cannot be transplanted across tenants, customers, or fields.
   - The DEK is wrapped by a pluggable Key Encryption Key (`KeyWrapper`) managed in KMS / HashiCorp Vault. Key rotation uses `reWrapDataKey` without re-encrypting rows; GDPR erasure deletes the wrapped DEK (crypto-shredding), rendering ciphertext permanently unreadable including in immutable backups.
4. **Blind indexing for lookup & velocity:**
   - Exact-match deduplication and Risk velocity keys use keyed `HMAC-SHA256` scoped by `tenantId + \0 + fieldName + \0 + normalizedValue` (`BlindIndexService`), avoiding cross-tenant correlation and plaintext storage in Redis.
5. **Token-only webhooks:**
   - `aegispay-notification-eda-svc` **never** calls detokenize and **never** writes raw PII to `webhook_deliveries.payloadJson` or Kafka retry/DLQ topics. Merchants resolve customer tokens inside their own systems.
6. **Least-privilege, audited access:**
   - `pii:tokenize` (write) is separated from `pii:detokenize` (read, denied by default).
   - Every detokenize call requires an explicit `purpose` and emits an immutable audit event (`caller`, `principalId`, `tenantId`, `token`, `purpose`, `correlationId`) — never the plaintext value.

## Consequences
- **Positive:** Dramatically smaller PCI/GDPR blast radius, clean GDPR erasure via crypto-shredding, swappable external vault boundary, and zero Kafka/Redis leakage of customer secrets.
- **Trade-off:** Extra network hop at edge ingestion to tokenize customer data and an isolated vault deployment zone (namespace, KMS keys, backups, and stricter RBAC) to operate.
