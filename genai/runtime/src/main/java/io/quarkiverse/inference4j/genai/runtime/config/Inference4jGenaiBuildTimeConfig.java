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
package io.quarkiverse.inference4j.genai.runtime.config;

import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Build-time configuration for the Inference4j GenAI extension (JVM-only in v1).
 */
@ConfigMapping(prefix = "quarkus.inference4j.genai")
@ConfigRoot(phase = ConfigPhase.BUILD_AND_RUN_TIME_FIXED)
public interface Inference4jGenaiBuildTimeConfig {

    /**
     * Text generation task ({@code TextGenerator}).
     */
    TaskToggle textGenerator();

    /**
     * Vision-language generation task ({@code VisionLanguageModel}).
     */
    TaskToggle visionLanguage();

    /**
     * Whisper speech recognition/translation task ({@code WhisperSpeechModel}).
     */
    TaskToggle whisper();

    interface TaskToggle {

        /**
         * Register a CDI bean for this task when {@code true}.
         */
        @WithDefault("false")
        boolean enabled();

        /**
         * Override global {@code quarkus.inference4j.warmup} for this task.
         */
        Optional<Boolean> warmup();
    }
}
