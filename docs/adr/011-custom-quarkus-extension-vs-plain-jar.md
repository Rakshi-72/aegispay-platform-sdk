# ADR 011: Custom Quarkus Extension (`aegispay-sdk-ext`) vs Plain JAR

- **Status:** Accepted

## Context
A plain "common-utils" JAR forces every microservice to manually register HTTP filters, exception mappers, Jackson customizers, Jandex indexing, reflection metadata, and architecture checks — leading to copy-paste drift and slow runtime scanning.

## Decision
Ship `aegispay-sdk-ext` as a split **`runtime/` + `deployment/`** Quarkus build-time extension:
- Registers `RequestContextCarrier`, `RequestContextInterceptor`, `RequestContextHttpFilter`, `ProblemDetailExceptionMapper`, `DeprecationHeaderFilter`, and `TolerantObjectMapperCustomizer` at build time.
- Indexes `aegispay-contract-quarkus-stubs` when present so gRPC Mutiny stubs & `@GrpcClient` injection work out of the box.
- Marks `org.apache.avro:avro` and `aegispay-contract-models-java` as `parentFirstArtifacts` to prevent `@QuarkusTest` split-classloader `ClassCastException`.
- Fails the build immediately if `aegis.sdk.arch=SOA` detects Kafka on the classpath.

## Consequences
- Microservices stay ultra-thin and GraalVM/Mandrel native-ready with zero boilerplate.
