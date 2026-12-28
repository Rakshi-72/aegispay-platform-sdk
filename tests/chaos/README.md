# Chaos & Resilience Drills (Toxiproxy)

| Drill | Fault Injected | Expected Behavior | Evidence / Metric |
| :--- | :--- | :--- | :--- |
| **Risk gRPC Timeout** | `risk_grpc` +350ms latency | `@Timeout(200ms)` + `@CircuitBreaker` + `@Fallback` apply `FailurePolicy` (`SOFT_REVIEW`) | `aegispay-payment-edsa-svc` stays 201 with riskScore=50 |
| **Redis Outage** | `redis` TCP cut | `RedisRiskAdapter` warns and falls back to L1 Caffeine + MongoDB | `risk-soa-svc` scoring continues serving |
| **Kafka Broker Pause** | `kafka` TCP cut | Payments commit atomically with `outbox_events` (`PENDING`); relay drains on recovery | `aegis_outbox_pending_count` rises then returns to 0 |
| **MongoDB Primary Step-Down** | `rs.stepDown()` in `mongosh` | `MongoRetryExecutor` retries `TransientTransactionError` with bounded backoff | Zero lost or half-committed payments |
| **Live Dual-CA Cert Rotation** | Replace leaf cert signed by `ca-v2` while `ca-bundle.pem` holds `ca-v1 + ca-v2` | Quarkus TLS Registry `reload-period: 30s` hot-reloads with zero failed handshakes | Continuous `k6` probe sees 0% TLS errors |
