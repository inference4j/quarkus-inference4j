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

import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Runtime configuration for the Inference4j LangChain4j extension.
 */
@ConfigMapping(prefix = "quarkus.inference4j.langchain4j")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface Inference4jLangChain4jRuntimeConfig {

    /**
     * Embedding model adapter configuration.
     */
    EmbeddingModelConfig embeddingModel();

    /**
     * PII redactor adapter configuration.
     */
    PiiRedactorConfig piiRedactor();

    /**
     * Audio document parser adapter configuration.
     */
    AudioDocumentParserConfig audioDocumentParser();

    /**
     * OCR document parser adapter configuration.
     */
    OcrDocumentParserConfig ocrDocumentParser();

    interface EmbeddingModelConfig {

        /**
         * Hugging Face repository ID. Falls back to {@code quarkus.inference4j.nlp.text-embedder.model-id} when unset.
         */
        Optional<String> modelId();

        /**
         * L2-normalize output embedding vectors when {@code true}.
         */
        @WithDefault("true")
        boolean normalize();

        /**
         * Optional Matryoshka truncation dimension on the underlying embedder.
         */
        Optional<Integer> dimensions();

        /**
         * Optional maximum token window length.
         */
        Optional<Integer> maxLength();

        /**
         * Optional token overlap stride for long inputs.
         */
        Optional<Integer> stride();

        /**
         * Optional prefix prepended to {@code QUERY} inputs.
         */
        Optional<String> queryPrefix();

        /**
         * Optional prefix prepended to {@code DOCUMENT} inputs.
         */
        Optional<String> documentPrefix();

        /**
         * Input type applied when a request omits one ({@code query} or {@code document}).
         */
        @WithDefault("document")
        String defaultInputType();

        /**
         * Optional known embedding vector size reported by {@code dimension()}.
         */
        Optional<Integer> dimension();

        /**
         * Optional model name reported in response metadata. Defaults to the resolved {@code model-id}.
         */
        Optional<String> responseModelName();
    }

    interface PiiRedactorConfig {

        /**
         * Labels to redact (case-insensitive) and default label list when adapting a {@code ZeroShotEntityRecognizer}.
         */
        Optional<List<String>> labels();

        /**
         * Minimum entity score required for redaction.
         */
        Optional<Float> minScore();

        /**
         * Per-label minimum entity scores overriding {@code min-score}.
         */
        Map<String, Float> labelMinScores();

        /**
         * Regex patterns matching full entity text that should remain unredacted and uncounted.
         */
        Optional<List<String>> keepPatterns();
    }

    interface AudioDocumentParserConfig {

        /**
         * Optional maximum character length when merging consecutive transcribed segments.
         */
        Optional<Integer> mergeSegments();
    }

    interface OcrDocumentParserConfig {

        /**
         * Optional minimum line recognition confidence kept by the OCR pipeline.
         */
        Optional<Float> minConfidence();
    }
}
