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

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.metrics.MicrometerRouterMetrics;
import io.github.inference4j.metrics.RouterMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jMetricsTest {

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar.addClass(TestMeterRegistryProducer.class));

    @Inject
    RouterMetrics routerMetrics;

    @Inject
    MeterRegistry meterRegistry;

    @Test
    void micrometerRouterMetricsIsRegisteredAndRecordsMeters() {
        assertThat(routerMetrics).isInstanceOf(MicrometerRouterMetrics.class);

        routerMetrics.recordSuccess("primary", "v1", 1_000_000L);
        routerMetrics.recordFailure("primary", "v1", 2_000_000L);
        routerMetrics.recordShadow("primary", "v2", 3_000_000L, true);

        assertThat(meterRegistry.find("inference4j.router.duration")
                .tag("router", "primary")
                .tag("route", "v1")
                .tag("outcome", "success")
                .timer()).isNotNull();
        assertThat(meterRegistry.find("inference4j.router.duration")
                .tag("router", "primary")
                .tag("route", "v1")
                .tag("outcome", "failure")
                .timer()).isNotNull();
        assertThat(meterRegistry.find("inference4j.router.shadow")
                .tag("router", "primary")
                .tag("route", "v2")
                .tag("success", "true")
                .counter().count()).isEqualTo(1.0);
    }

    @Singleton
    static class TestMeterRegistryProducer {

        @Produces
        @Singleton
        SimpleMeterRegistry simpleMeterRegistry() {
            return new SimpleMeterRegistry();
        }
    }
}
