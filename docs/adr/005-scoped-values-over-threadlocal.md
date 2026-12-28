# ADR 005: Java 25 `ScopedValue` Over `ThreadLocal`

- **Status:** Accepted

## Context
Quarkus virtual threads (`@RunOnVirtualThread`) spawn thousands of lightweight threads per second. Classic `ThreadLocal` is mutable, prone to leaks when `remove()` is skipped, and adds memory overhead across pooled/virtual threads.

## Decision
Carry `RequestContext` (`tenantId`, `correlationId`, `requestId`, `principalId`, `apiVersion`, `locale`) and MongoDB `ClientSession` using **Java 25 `ScopedValue` (JEP 506)** via `RequestContextHolder`, bridged defensively into MDC (`new HashMap<>()` snapshot copy) for structured logs. Ban `ThreadLocal` in all services via ArchUnit (`AegisArchRules.noThreadLocalInServices`).

## Consequences
- Immutable, bounded-lifetime context propagation with zero cross-request leakage.
- Verified statically by ArchUnit on every service build.
