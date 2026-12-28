# JVM vs Mandrel Native Benchmarks

> **Status:** Pending execution (requires Docker Desktop + Mandrel container build + `k6`). **No synthetic numbers are fabricated here.**

## Measurement Matrix

| Service | Mode | Image Size (MB) | Cold Start to Ready (ms) | Idle RSS (MB) | Peak RSS @ 500 RPS (MB) | p95 Latency (ms) | p99 Latency (ms) |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `aegispay-payment-edsa-svc` | JVM (Temurin 25) | TBD | TBD | TBD | TBD | TBD | TBD |
| `aegispay-payment-edsa-svc` | Native (Mandrel) | TBD | TBD | TBD | TBD | TBD | TBD |
| `aegispay-risk-soa-svc` | JVM (Temurin 25) | TBD | TBD | TBD | TBD | TBD | TBD |
| `aegispay-risk-soa-svc` | Native (Mandrel) | TBD | TBD | TBD | TBD | TBD | TBD |
| `aegispay-ledger-edsa-svc` | JVM (Temurin 25) | TBD | TBD | TBD | TBD | TBD | TBD |
| `aegispay-notification-eda-svc` | JVM (Temurin 25) | TBD | TBD | TBD | TBD | TBD | TBD |

## How to Reproduce
1. Build both images using [Dockerfile.jvm](file:///D:/coding/aegispay-platform-sdk/infra/docker/Dockerfile.jvm) and [Dockerfile.native](file:///D:/coding/aegispay-platform-sdk/infra/docker/Dockerfile.native).
2. Capture image size: `docker images aegispay/* --format "{{.Repository}}:{{.Tag}}\t{{.Size}}"`.
3. Capture startup time from container start until `GET /q/health/ready` returns `200`.
4. Capture RSS with `docker stats --no-stream` before and during `k6 run tests/load/payments-smoke.js`.
5. Record results above (and explain trade-off: Native excels for fast-scaling serverless/sidecars & low idle RAM; JVM excels for sustained peak throughput, G1/ZGC ergonomics, and JFR profiling).
