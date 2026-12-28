package com.aegispay.sdk.ext.deployment;

import com.aegispay.sdk.core.ProblemDetail;
import com.aegispay.sdk.ext.runtime.AegisSdkConfig;
import com.aegispay.sdk.ext.runtime.DeprecationHeaderFilter;
import com.aegispay.sdk.ext.runtime.ProblemDetailExceptionMapper;
import com.aegispay.sdk.ext.runtime.RequestContextCarrier;
import com.aegispay.sdk.ext.runtime.RequestContextHttpFilter;
import com.aegispay.sdk.ext.runtime.RequestContextInterceptor;
import com.aegispay.sdk.ext.runtime.ServiceArch;
import com.aegispay.sdk.ext.runtime.TolerantObjectMapperCustomizer;
import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.bootstrap.classloading.QuarkusClassLoader;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;
import io.quarkus.deployment.builditem.IndexDependencyBuildItem;
import io.quarkus.deployment.builditem.nativeimage.ReflectiveClassBuildItem;

public class AegisSdkProcessor {
    private static final String FEATURE = "aegispay-sdk";

    @BuildStep
    FeatureBuildItem feature(AegisSdkConfig config) {
        if (config.enabled() && config.arch() == ServiceArch.SOA && isKafkaPresent()) {
            throw new IllegalStateException(
                    "Architecture violation: aegis.sdk.arch=SOA forbids Kafka dependencies on classpath");
        }
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    void registerBeans(
            AegisSdkConfig config,
            BuildProducer<IndexDependencyBuildItem> indexedDependencies,
            BuildProducer<AdditionalBeanBuildItem> additionalBeans,
            BuildProducer<ReflectiveClassBuildItem> reflectiveClasses) {
        if (!config.enabled()) {
            return;
        }

        indexedDependencies.produce(new IndexDependencyBuildItem("com.aegispay", "aegispay-sdk-ext"));
        if (QuarkusClassLoader.isClassPresentAtRuntime("com.aegispay.contract.risk.v1.RiskScoringService")) {
            indexedDependencies.produce(new IndexDependencyBuildItem("com.aegispay", "aegispay-contract-quarkus-stubs"));
        }

        additionalBeans.produce(AdditionalBeanBuildItem.unremovableOf(RequestContextCarrier.class));
        additionalBeans.produce(AdditionalBeanBuildItem.unremovableOf(RequestContextInterceptor.class));

        if (QuarkusClassLoader.isClassPresentAtRuntime("jakarta.ws.rs.ext.ExceptionMapper")) {
            additionalBeans.produce(AdditionalBeanBuildItem.unremovableOf(RequestContextHttpFilter.class));
            additionalBeans.produce(AdditionalBeanBuildItem.unremovableOf(ProblemDetailExceptionMapper.class));
            additionalBeans.produce(AdditionalBeanBuildItem.unremovableOf(DeprecationHeaderFilter.class));
        }

        if (QuarkusClassLoader.isClassPresentAtRuntime("io.quarkus.jackson.ObjectMapperCustomizer")) {
            additionalBeans.produce(AdditionalBeanBuildItem.unremovableOf(TolerantObjectMapperCustomizer.class));
        }

        reflectiveClasses.produce(ReflectiveClassBuildItem.builder(ProblemDetail.class).methods().fields().build());
    }

    private static boolean isKafkaPresent() {
        return QuarkusClassLoader.isClassPresentAtRuntime("org.apache.kafka.clients.producer.KafkaProducer")
                || QuarkusClassLoader.isClassPresentAtRuntime("io.smallrye.reactive.messaging.kafka.KafkaConnector");
    }
}
