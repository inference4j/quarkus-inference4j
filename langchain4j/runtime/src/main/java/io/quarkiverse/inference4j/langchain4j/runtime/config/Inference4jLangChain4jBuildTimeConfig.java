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
package io.quarkiverse.inference4j.langchain4j.runtime.config;

import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Build-time configuration for the Inference4j LangChain4j extension.
 */
@ConfigMapping(prefix = "quarkus.inference4j.langchain4j")
@ConfigRoot(phase = ConfigPhase.BUILD_AND_RUN_TIME_FIXED)
public interface Inference4jLangChain4jBuildTimeConfig {

    /**
     * Register {@code Inference4jPromptInjectionGuardrail} ({@code InputGuardrail}) backed by the
     * {@code PromptInjectionDetector} bean.
     */
    AdapterToggle promptInjectionGuardrail();

    /**
     * Register an {@code EmbeddingModel} backed by {@code SentenceTransformerEmbedder}.
     */
    NamedModelToggle embeddingModel();

    /**
     * Register {@code Inference4jScoringModel} ({@code ScoringModel}) backed by the {@code SearchReranker} bean.
     */
    AdapterToggle scoringModel();

    /**
     * Register {@code Inference4jPiiRedactor} ({@code DocumentTransformer}) and its {@code TextSegmentTransformer}.
     */
    PiiRedactorBuildConfig piiRedactor();

    /**
     * Register {@code Inference4jAudioDocumentParser} ({@code @Named("inference4j-audio") DocumentParser}) backed
     * by the {@code SpeechRecognizer} bean.
     */
    AdapterToggle audioDocumentParser();

    /**
     * Register {@code Inference4jOcrDocumentParser} ({@code @Named("inference4j-ocr") DocumentParser}) backed by
     * {@code OcrPipeline}.
     */
    AdapterToggle ocrDocumentParser();

    /**
     * Register {@code Inference4jChatModel} ({@code ChatModel}) and {@code Inference4jStreamingChatModel}
     * ({@code StreamingChatModel}) backed by the optional {@code TextGenerator} bean from
     * {@code quarkus-inference4j-genai}.
     */
    NamedModelToggle chatModel();

    interface AdapterToggle {

        /**
         * Register a CDI bean for this adapter when {@code true}.
         */
        @WithDefault("false")
        boolean enabled();

        /**
         * Override global {@code quarkus.inference4j.warmup} for this adapter.
         */
        Optional<Boolean> warmup();
    }

    interface NamedModelToggle extends AdapterToggle {

        /**
         * Optional {@code @io.quarkiverse.langchain4j.ModelName} CDI qualifier value.
         */
        Optional<String> modelName();
    }

    interface PiiRedactorBuildConfig extends AdapterToggle {

        /**
         * Which recognizer bean backs {@code Inference4jPiiRedactor}.
         */
        @WithDefault("zero-shot")
        PiiRecognizerSource source();
    }

    enum PiiRecognizerSource {
        ZERO_SHOT,
        NAMED_ENTITY_RECOGNIZER
    }
}
