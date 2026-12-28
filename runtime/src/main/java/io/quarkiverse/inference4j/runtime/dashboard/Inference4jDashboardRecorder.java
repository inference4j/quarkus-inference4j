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
package io.quarkiverse.inference4j.runtime.dashboard;

import io.quarkiverse.inference4j.runtime.config.Inference4jRuntimeConfig;
import io.quarkus.runtime.RuntimeValue;
import io.quarkus.runtime.annotations.Recorder;
import io.vertx.core.Handler;
import io.vertx.ext.web.RoutingContext;

/**
 * Runtime recorder creating the Vert.x handler for the model cache dashboard.
 */
@Recorder
public class Inference4jDashboardRecorder {

    private final RuntimeValue<Inference4jRuntimeConfig> runtimeConfig;

    public Inference4jDashboardRecorder(RuntimeValue<Inference4jRuntimeConfig> runtimeConfig) {
        this.runtimeConfig = runtimeConfig;
    }

    public Handler<RoutingContext> rootHandler(String subPath) {
        return new Inference4jDashboardHandler(subPath, runtimeConfig.getValue().dashboard().readOnly(), true);
    }

    public Handler<RoutingContext> dashboardHandler(String subPath) {
        return new Inference4jDashboardHandler(subPath, runtimeConfig.getValue().dashboard().readOnly(), false);
    }
}
