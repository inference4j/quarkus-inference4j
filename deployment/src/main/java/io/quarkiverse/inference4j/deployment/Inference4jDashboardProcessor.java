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

import io.quarkiverse.inference4j.runtime.config.Inference4jBuildTimeConfig;
import io.quarkiverse.inference4j.runtime.dashboard.Inference4jDashboardRecorder;
import io.quarkus.deployment.Capabilities;
import io.quarkus.deployment.Capability;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.annotations.ExecutionTime;
import io.quarkus.deployment.annotations.Record;
import io.quarkus.runtime.configuration.ConfigurationException;
import io.quarkus.vertx.http.deployment.spi.RouteBuildItem;
import io.vertx.core.Handler;
import io.vertx.ext.web.RoutingContext;

/**
 * Registers Vert.x non-application routes for the standalone model cache dashboard and JSON API.
 */
public class Inference4jDashboardProcessor {

    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    void registerDashboardRoutes(
            Capabilities capabilities,
            Inference4jBuildTimeConfig buildConfig,
            Inference4jDashboardRecorder recorder,
            BuildProducer<RouteBuildItem> routes) {
        if (!capabilities.isPresent(Capability.VERTX_HTTP) || !buildConfig.dashboard().enabled()) {
            return;
        }
        String subPath = normalizeSubPath(buildConfig.dashboard().path());
        Handler<RoutingContext> rootHandler = recorder.rootHandler(subPath);
        Handler<RoutingContext> dashboardHandler = recorder.dashboardHandler(subPath);

        routes.produce(RouteBuildItem.newFrameworkRoute(subPath)
                .asBlockingRoute()
                .withRequestHandler(rootHandler)
                .displayOnNotFoundPage("Inference4j Model Cache Dashboard")
                .build());
        routes.produce(RouteBuildItem.newFrameworkRoute(subPath + "/*")
                .asBlockingRoute()
                .withRequestHandler(dashboardHandler)
                .build());
    }

    static String normalizeSubPath(String rawPath) {
        String trimmed = rawPath == null ? "" : rawPath.trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isEmpty()) {
            throw new ConfigurationException("quarkus.inference4j.dashboard.path must not be empty or '/'");
        }
        return trimmed;
    }
}
