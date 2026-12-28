# Runbook: Dual-CA TLS Rotation & Ledger Reconciliation Drift

## Zero-Downtime Certificate Rotation
1. Confirm `ca-bundle.pem` contains both old (`ca-v1`) and new (`ca-v2`) root CAs.
2. Issue new leaf certificates signed by `ca-v2` into `infra/pki/generated/` (or update Kubernetes Secret mount).
3. Wait `>= 30s` (`quarkus.tls.*.reload-period: 30s`) and verify zero TLS handshake errors in Envoy/Prometheus.
4. Confirm `aegis_tls_cert_days_remaining > 30` across all pods.
5. Only after all clients and servers trust and present `ca-v2` certs, remove `ca-v1` from `ca-bundle.pem`.

## Ledger Reconciliation Drift (`AegisLedgerReconciliationDrift`)
1. Page on-call immediately — `aegis_ledger_reconciliation_drift` must ALWAYS equal `0`.
2. Freeze automated payouts/refunds for the affected `tenantId` if drift persists > 1m.
3. Inspect latest `journal_entries` (each doc embeds balanced `lines[]`) vs `accounts.balance` (`Decimal128`) and check `inbox_events` for any partial failure or manual DB mutation.
4. Never mutate past `journal_entries` — post an explicit reversing/compensating journal entry and attach the post-mortem link.
