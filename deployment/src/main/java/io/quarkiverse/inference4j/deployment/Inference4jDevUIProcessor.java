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
import io.quarkus.deployment.Capabilities;
import io.quarkus.deployment.Capability;
import io.quarkus.deployment.IsDevelopment;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.devui.spi.page.CardPageBuildItem;
import io.quarkus.devui.spi.page.Page;

/**
 * Adds the Inference4j card to Quarkus Dev UI in dev mode, linking to the standalone cache dashboard when enabled.
 */
public class Inference4jDevUIProcessor {

    @BuildStep(onlyIf = IsDevelopment.class)
    CardPageBuildItem devUiCard(
            Capabilities capabilities,
            Inference4jBuildTimeConfig buildConfig) {
        CardPageBuildItem card = new CardPageBuildItem();
        card.addLibraryVersion("io.github.inference4j", "inference4j-core", "inference4j",
                "https://inference4j.github.io/inference4j/");
        card.addLibraryVersion("com.microsoft.onnxruntime", "onnxruntime", "ONNX Runtime",
                "https://onnxruntime.ai/");
        if (capabilities.isPresent(Capability.VERTX_HTTP) && buildConfig.dashboard().enabled()) {
            String subPath = Inference4jDashboardProcessor.normalizeSubPath(buildConfig.dashboard().path());
            card.addPage(Page.externalPageBuilder("Model Cache Dashboard")
                    .url("/q/" + subPath + "/")
                    .isHtmlContent()
                    .icon("font-awesome-solid:database"));
        }
        card.addPage(Page.externalPageBuilder("Documentation")
                .url("https://inference4j.github.io/inference4j/")
                .doNotEmbed()
                .icon("font-awesome-solid:book"));
        return card;
    }
}
