# AegisPay Platform SDK & Infrastructure

Single shared repository housing AegisPay's BOM, parent POM, contracts (OpenAPI 3.1, AsyncAPI 3.1, Protobuf v3, Avro), modular Java 25 SDK libraries, custom Quarkus build-time extension, local/K8s infrastructure, load/chaos tests, runbooks, and ADRs (`001–015`).

## Workspace Repositories (`D:\coding\`)

Open all 6 repos together in VS Code via [aegispay.code-workspace](file:///D:/coding/aegispay.code-workspace).

| Repository | Tag | Role |
| :--- | :---: | :--- |
| `aegispay-platform-sdk` | SDK | BOM, parent, contracts, 11 SDK libs, `infra/`, `tests/`, `docs/` |
| `aegispay-payment-edsa-svc` | `edsa` | Payment orchestrator (REST `/v1` deprecated + `/v2`, gRPC risk client, MongoDB ACID Outbox, Kafka) |
| `aegispay-ledger-edsa-svc` | `edsa` | Double-entry ledger (Kafka Inbox `E11000`, MongoDB `Decimal128`, REST read + `ETag`/cursor) |
| `aegispay-risk-soa-svc` | `soa` | Pure sync gRPC/REST risk engine (YAML Rule AST, L1 Caffeine + L2 Redis, Pub/Sub invalidation, **zero Kafka**) |
| `aegispay-notification-eda-svc` | `eda` | Pure async webhook delivery (retry ladder `1m/10m/1h`, DLQ, Kafka replay command topic, HMAC, SSRF guard, **zero business HTTP**) |
| `aegispay-deploy` | GitOps | Umbrella Helm chart, `values-default.yaml`, `namespaces/*.yaml`, Argo CD `ApplicationSet`, env branches (`iso` → `qcp` → `uat` → `pdt` → `prd`) |

## Quick Start
```bash
# 1. Install SDK, BOM, parent, and generated contracts into local ~/.m2
mvn -B -ntp clean install

# 2. Verify all 4 microservices independently
mvn -B -ntp clean verify # run inside each service repo

# 3. Generate local dual-CA mTLS certs (gitignored under infra/pki/generated/)
bash infra/pki/generate-certs.sh

# 4. Boot local infra (requires Docker Desktop)
docker compose -f infra/docker-compose.yml up -d
# Optional gateway (Envoy + mTLS) or Splunk HEC:
docker compose -f infra/docker-compose.yml --profile gateway up -d
docker compose -f infra/docker-compose.yml --profile splunk up -d

# 5. Lint deployment Helm chart (from ../aegispay-deploy) & run load/chaos drills
helm lint ../aegispay-deploy
helm template aegispay ../aegispay-deploy -f ../aegispay-deploy/values-default.yaml -f ../aegispay-deploy/namespaces/aegispay-pci.yaml
k6 run tests/load/payments-smoke.js
bash tests/chaos/toxiproxy-drills.sh risk-timeout
```

## Documentation Index
- **ADRs (`001–015`):** `docs/adr/`
- **Runbooks:** `docs/runbooks/`
- **Benchmarks:** `docs/benchmarks.md`
- **Splunk SPL Cheatsheet:** `docs/splunk-spl-cheatsheet.md`
- **Platform contracts:** `platform-contracts/` (OpenAPI, AsyncAPI, Avro, Protobuf)
- **Outbox delivery semantics:** [ADR 007](docs/adr/007-mongo-outbox-vs-change-streams-debezium.md) and [ADR 014](docs/adr/014-acknowledgement-aware-outbox-publishing-and-durable-retry-accounting.md)
- **Risk Redis disabled-mode semantics:** [ADR 015](docs/adr/015-risk-redis-fail-closed-disabled-mode.md)
- **Library & TODO Plan:** [aegispay-libs-plan.md](file:///D:/coding/aegispay-libs-plan.md) *(tracks splitting `platform-contracts/` into a git submodule once GitHub remotes exist)*
