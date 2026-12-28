package com.aegispay.sdk.ext.runtime;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import java.util.Optional;

/**
 * Configuration root for the AegisPay platform SDK Quarkus extension.
 */
@ConfigMapping(prefix = "aegis.sdk")
@ConfigRoot(phase = ConfigPhase.BUILD_AND_RUN_TIME_FIXED)
public interface AegisSdkConfig {

    /**
     * Enables or disables automatic registration of AegisPay SDK beans and filters.
     */
    @WithDefault("true")
    boolean enabled();

    /**
     * Declares the service architecture tag (SOA, EDA, or EDSA) enforced at build time.
     */
    @WithDefault("EDSA")
    ServiceArch arch();

    /**
     * Enables RFC 8594 Deprecation, Sunset, and Link headers on v1 endpoints.
     */
    @WithDefault("false")
    boolean deprecationEnabled();

    /**
     * ISO-8601 instant when the v1 API entered deprecation.
     */
    Optional<String> deprecationDate();

    /**
     * ISO-8601 instant when the v1 API is scheduled for removal.
     */
    Optional<String> sunsetDate();

    /**
     * Successor URI path linked via the RFC 8594 Link header.
     */
    Optional<String> successorUri();

    /**
     * Allows falling back to {@code X-Aegis-Tenant-Id} when no verified JWT principal is present.
     * Keep {@code false} (fail-closed) in production; enable only for tests or mTLS-isolated internal hops.
     */
    @WithDefault("false")
    boolean allowInternalTenantHeader();
}
