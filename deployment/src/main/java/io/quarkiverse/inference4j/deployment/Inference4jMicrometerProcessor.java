/*
 * Copyright 2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.quarkiverse.inference4j.deployment;

import jakarta.inject.Singleton;

import org.jboss.jandex.ClassType;
import org.jboss.jandex.DotName;

import io.github.inference4j.metrics.RouterMetrics;
import io.quarkiverse.inference4j.runtime.config.Inference4jBuildTimeConfig;
import io.quarkiverse.inference4j.runtime.metrics.Inference4jMicrometerRecorder;
import io.quarkus.arc.deployment.SyntheticBeanBuildItem;
import io.quarkus.deployment.Capabilities;
import io.quarkus.deployment.Capability;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.annotations.ExecutionTime;
import io.quarkus.deployment.annotations.Record;

/**
 * Registers a Micrometer-backed {@link RouterMetrics} bean when Micrometer is present and enabled.
 */
public class Inference4jMicrometerProcessor {

    private static final ClassType METER_REGISTRY_TYPE = ClassType
            .create(DotName.createSimple("io.micrometer.core.instrument.MeterRegistry"));

    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    void registerMicrometerMetrics(
            Capabilities capabilities,
            Inference4jBuildTimeConfig buildConfig,
            Inference4jMicrometerRecorder recorder,
            BuildProducer<SyntheticBeanBuildItem> beans) {
        if (capabilities.isPresent(Capability.METRICS) && buildConfig.metrics().enabled()) {
            beans.produce(SyntheticBeanBuildItem.configure(RouterMetrics.class)
                    .scope(Singleton.class)
                    .defaultBean()
                    .setRuntimeInit()
                    .addInjectionPoint(METER_REGISTRY_TYPE)
                    .createWith(recorder.micrometerRouterMetricsCreator())
                    .done());
        }
    }
}
