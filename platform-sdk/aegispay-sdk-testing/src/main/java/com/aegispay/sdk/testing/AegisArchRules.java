package com.aegispay.sdk.testing;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.lang.ArchRule;

/**
 * Reusable ArchUnit fitness functions enforcing AegisPay architectural boundaries across all services.
 */
public final class AegisArchRules {

    private AegisArchRules() {}

    public static ArchRule domainMustBeFrameworkFree(String domainPackagePattern) {
        return noClasses()
                .that().resideInAPackage(domainPackagePattern)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "io.quarkus..",
                        "jakarta.ws.rs..",
                        "jakarta.enterprise..",
                        "com.mongodb..",
                        "org.bson..",
                        "org.apache.kafka..",
                        "io.smallrye.reactive.messaging..",
                        "com.fasterxml.jackson..",
                        "com.aegispay.contract..")
                .as("Hexagonal domain core must remain pure Java without framework, driver, or wire-contract dependencies");
    }

    public static ArchRule noRawMongoCollectionOutsidePersistenceSdk() {
        return noClasses()
                .that().resideOutsideOfPackage("com.aegispay.sdk.persistence.mongo..")
                .and().resideOutsideOfPackage("com.aegispay.sdk.messaging..")
                .should().dependOnClassesThat().haveFullyQualifiedName("com.mongodb.client.MongoCollection")
                .as("Services must access MongoDB via TenantScopedCollection rather than raw MongoCollection");
    }

    public static ArchRule noThreadLocalInServices() {
        return noThreadLocalIn("com.aegispay.services..");
    }

    public static ArchRule noThreadLocalIn(String packagePattern) {
        return noClasses()
                .that().resideInAPackage(packagePattern)
                .should().dependOnClassesThat().haveFullyQualifiedName("java.lang.ThreadLocal")
                .as("Services must use Java 25 ScopedValue (RequestContextHolder) instead of ThreadLocal");
    }

    public static ArchRule noStdoutOrStderrLogging() {
        return noClasses()
                .should().accessField(System.class, "out")
                .orShould().accessField(System.class, "err")
                .as("Use structured logging instead of System.out / System.err");
    }

    public static ArchRule soaServiceMustNotUseKafka(String soaPackagePattern) {
        return noClasses()
                .that().resideInAPackage(soaPackagePattern)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.apache.kafka..",
                        "io.smallrye.reactive.messaging..",
                        "com.aegispay.sdk.messaging..")
                .as("*-soa-svc services must remain strictly synchronous without Kafka dependencies");
    }

    public static ArchRule edaServiceMustNotExposeHttpEndpoints(String edaPackagePattern) {
        return noClasses()
                .that().resideInAPackage(edaPackagePattern)
                .should().beAnnotatedWith("jakarta.ws.rs.Path")
                .as("*-eda-svc services must not expose inbound business HTTP endpoints");
    }
}
