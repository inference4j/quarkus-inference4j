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
 * Runtime configuration for the Inference4j GenAI extension.
 */
@ConfigMapping(prefix = "quarkus.inference4j.genai")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface Inference4jGenaiRuntimeConfig {

    /**
     * Text generator configuration.
     */
    TextGeneratorConfig textGenerator();

    /**
     * Vision-language model configuration.
     */
    VisionLanguageConfig visionLanguage();

    /**
     * Whisper speech model configuration.
     */
    WhisperConfig whisper();

    interface TextGeneratorConfig {

        /**
         * Preset name ({@code phi-3-mini}, {@code phi-4-mini}, {@code deepseek-r1-1.5b}, {@code qwen3-0.6b},
         * {@code smollm3-3b}).
         */
        @WithDefault("phi-3-mini")
        String model();

        /**
         * Total token limit (prompt plus generated tokens).
         */
        Optional<Integer> maxLength();

        /**
         * Maximum number of newly generated tokens per call.
         */
        Optional<Integer> maxNewTokens();

        /**
         * Sampling temperature ({@code 0} for greedy decoding).
         */
        Optional<Double> temperature();

        /**
         * Top-k sampling limit.
         */
        Optional<Integer> topK();

        /**
         * Nucleus (top-p) sampling threshold.
         */
        Optional<Double> topP();

        /**
         * Penalty applied to repeated tokens.
         */
        Optional<Double> repetitionPenalty();

        /**
         * Maximum intra-op threads per ONNX Runtime session.
         */
        Optional<Integer> intraOpThreads();
    }

    interface VisionLanguageConfig {

        /**
         * Preset name ({@code phi-3.5-vision}, {@code qwen3-vl-2b}).
         */
        @WithDefault("phi-3.5-vision")
        String model();

        /**
         * Total token limit (image tokens, prompt, and generated tokens).
         */
        Optional<Integer> maxLength();

        /**
         * Sampling temperature ({@code 0} for greedy decoding).
         */
        Optional<Double> temperature();

        /**
         * Top-k sampling limit.
         */
        Optional<Integer> topK();

        /**
         * Nucleus (top-p) sampling threshold.
         */
        Optional<Double> topP();

        /**
         * Maximum intra-op threads per ONNX Runtime session.
         */
        Optional<Integer> intraOpThreads();
    }

    interface WhisperConfig {

        /**
         * Hugging Face repository ID for the Whisper GenAI export.
         */
        @WithDefault("inference4j/whisper-small-genai")
        String modelId();

        /**
         * Source language code.
         */
        @WithDefault("en")
        String language();

        /**
         * Task mode: {@code transcribe} or {@code translate}.
         */
        @WithDefault("transcribe")
        String task();

        /**
         * Total token limit per Whisper pass.
         */
        Optional<Integer> maxLength();

        /**
         * Sampling temperature ({@code 0} for greedy decoding).
         */
        Optional<Double> temperature();

        /**
         * Top-k sampling limit.
         */
        Optional<Integer> topK();

        /**
         * Nucleus (top-p) sampling threshold.
         */
        Optional<Double> topP();

        /**
         * Maximum intra-op threads per ONNX Runtime session.
         */
        Optional<Integer> intraOpThreads();
    }
}
