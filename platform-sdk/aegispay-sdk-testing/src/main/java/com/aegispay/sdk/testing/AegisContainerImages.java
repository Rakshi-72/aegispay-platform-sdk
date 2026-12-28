package com.aegispay.sdk.testing;

/**
 * Pinned container image tags matching {@code infra/docker-compose.yml} for Testcontainers.
 */
public final class AegisContainerImages {
    public static final String MONGODB = "mongo:8.0";
    public static final String KAFKA = "apache/kafka:3.8.0";
    public static final String REDIS = "redis:7.4-alpine";
    public static final String KEYCLOAK = "quay.io/keycloak/keycloak:26.0";
    public static final String APICURIO = "apicurio/apicurio-registry:latest";

    private AegisContainerImages() {}
}
