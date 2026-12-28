# ADR 009: Zero-Trust mTLS & Quarkus TLS Registry

- **Status:** Accepted

## Context
Terminating TLS only at the API gateway leaves internal east-west traffic vulnerable to lateral spoofing, and static keystores force pod restarts on every certificate rotation.

## Decision
1. **Double verification:** Envoy terminates edge TLS 1.3 and validates Keycloak RS256 JWTs (`tid` claim + audience), forwarding `Authorization` so Quarkus services can re-verify independently.
2. **mTLS everywhere:** Activate named Quarkus TLS Registry buckets (`internal-mtls`, `grpc-internal`, `webhook-outbound`) via `%mtls` with `TLSv1.3`, `client-auth: required`, and **`reload-period: 30s`**.
3. **Dual-CA truststore rotation:** `ca-bundle.pem` trusts both `ca-v1` and standby `ca-v2`, allowing leaf certs to roll without handshake downtime (verified by `infra/pki/generate-certs.sh`).
4. Monitor expiry via `TlsCertExpiryCheck` + Prometheus alert `AegisTlsCertExpiringSoon`.

## Consequences
- Eliminates restart-driven rotation outages; local tests remain plaintext unless `-Dquarkus.profile=mtls` is enabled.
