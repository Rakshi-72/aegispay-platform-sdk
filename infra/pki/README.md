# Local Zero-Trust PKI, Envoy & Keycloak Setup

Private keys and generated certificates are written to `infra/pki/generated/`, which is `.gitignore`d — never commit them.

## 1. Generate Dual-CA Dev Certificates
```bash
bash infra/pki/generate-certs.sh
```
This creates:
- `ca-v1.pem` (active CA) and `ca-v2.pem` (standby rotation CA)
- `ca-bundle.pem` (combined dual-CA truststore for zero-downtime rotation)
- `envoy-server.{pem,key}` (TLS 1.3 edge listener `:8443`)
- `envoy-client.{pem,key}` (Envoy upstream mTLS identity)
- Leaf certs (`serverAuth,clientAuth`) for `payment-edsa-svc`, `ledger-edsa-svc`, `risk-soa-svc`, and `notification-eda-svc` (signed by `ca-v2` to prove dual-CA verification)

## 2. Boot Keycloak + Envoy (requires Docker Desktop)
```bash
docker compose -f infra/docker-compose.yml up -d keycloak
docker compose -f infra/docker-compose.yml --profile gateway up -d envoy
```
Keycloak imports `infra/keycloak/aegispay-realm.json` automatically with M2M clients:
- `merchant-a-client` (`tid=merchant-a`, roles: `payment:read`, `payment:write`, `ledger:read`, `risk:admin`)
- `merchant-b-client` (`tid=merchant-b`, roles: `payment:read`, `payment:write`, `ledger:read`)

## 3. Start Services with Live-Reload mTLS (`%mtls` profile)
```bash
mvn quarkus:dev -Dquarkus.profile=mtls
```
All three services load PEM keystores and `ca-bundle.pem` via Quarkus TLS Registry with `reload-period: 30s`, `TLSv1.3`, and `client-auth: required`.
