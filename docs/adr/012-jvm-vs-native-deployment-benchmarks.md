# ADR 012: JVM (Temurin 25) vs Mandrel Native Deployment Strategy

- **Status:** Accepted

## Context
Quarkus compiles seamlessly to both layered JVM images and GraalVM/Mandrel native binaries, each with distinct operational trade-offs.

## Decision
Maintain both hardened Dockerfiles (`infra/docker/Dockerfile.jvm` and `Dockerfile.native`), both running non-root UID `1001`, and benchmark actual workloads in `docs/benchmarks.md`:
- Prefer **JVM (Temurin 25 LTS)** for sustained high-throughput services needing ZGC/G1 ergonomics, JIT peak throughput, and deep JFR profiling (`payment-edsa`, `ledger-edsa`).
- Evaluate **Native (Mandrel)** for rapid autoscaling, tight memory budgets, or low-footprint edge/worker deployments (`risk-soa`, `notification-eda`).

## Consequences
- Reflection metadata stays clean in `aegispay-sdk-ext` from day one so switching modes requires zero application rewrites.
