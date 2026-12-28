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
package io.quarkiverse.inference4j.langchain4j.runtime;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

import dev.langchain4j.data.segment.TextSegmentTransformer;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.request.EmbeddingInputType;
import io.github.inference4j.audio.SpeechRecognizer;
import io.github.inference4j.langchain4j.Inference4jAudioDocumentParser;
import io.github.inference4j.langchain4j.Inference4jEmbeddingModel;
import io.github.inference4j.langchain4j.Inference4jPiiRedactor;
import io.github.inference4j.langchain4j.Inference4jPromptInjectionGuardrail;
import io.github.inference4j.langchain4j.Inference4jScoringModel;
import io.github.inference4j.model.ModelSource;
import io.github.inference4j.nlp.NamedEntity;
import io.github.inference4j.nlp.NamedEntityRecognizer;
import io.github.inference4j.nlp.PromptInjectionDetector;
import io.github.inference4j.nlp.SearchReranker;
import io.github.inference4j.nlp.SentenceTransformerEmbedder;
import io.github.inference4j.nlp.ZeroShotEntityRecognizer;
import io.quarkiverse.inference4j.langchain4j.runtime.config.Inference4jLangChain4jRuntimeConfig;
import io.quarkiverse.inference4j.langchain4j.runtime.config.Inference4jLangChain4jRuntimeConfig.EmbeddingModelConfig;
import io.quarkiverse.inference4j.langchain4j.runtime.config.Inference4jLangChain4jRuntimeConfig.PiiRedactorConfig;
import io.quarkiverse.inference4j.runtime.config.Inference4jRuntimeConfig;
import io.quarkus.arc.ClientProxy;
import io.quarkus.arc.SyntheticCreationalContext;
import io.quarkus.runtime.RuntimeValue;
import io.quarkus.runtime.annotations.Recorder;

/**
 * Runtime recorder supplying synthetic CDI bean factories for {@code inference4j-langchain4j} adapters.
 */
@Recorder
public class Inference4jLangChain4jRecorder {

    private final RuntimeValue<Inference4jLangChain4jRuntimeConfig> lc4jConfig;
    private final RuntimeValue<Inference4jRuntimeConfig> coreConfig;

    public Inference4jLangChain4jRecorder(
            RuntimeValue<Inference4jLangChain4jRuntimeConfig> lc4jConfig,
            RuntimeValue<Inference4jRuntimeConfig> coreConfig) {
        this.lc4jConfig = lc4jConfig;
        this.coreConfig = coreConfig;
    }

    public Function<SyntheticCreationalContext<Inference4jPromptInjectionGuardrail>, Inference4jPromptInjectionGuardrail> promptInjectionGuardrailCreator() {
        return ctx -> new Inference4jPromptInjectionGuardrail(ctx.getInjectedReference(PromptInjectionDetector.class));
    }

    public Function<SyntheticCreationalContext<Inference4jScoringModel>, Inference4jScoringModel> scoringModelCreator() {
        return ctx -> new Inference4jScoringModel(ctx.getInjectedReference(SearchReranker.class));
    }

    public Function<SyntheticCreationalContext<EmbeddingModel>, EmbeddingModel> embeddingModelCreator() {
        return ctx -> {
            ModelSource source = ctx.getInjectedReference(ModelSource.class);
            EmbeddingModelConfig cfg = lc4jConfig.getValue().embeddingModel();
            String modelId = cfg.modelId()
                    .filter(s -> !s.isBlank())
                    .or(() -> coreConfig.getValue().nlp().textEmbedder().modelId().filter(s -> !s.isBlank()))
                    .orElseThrow(() -> new IllegalStateException(
                            "quarkus.inference4j.langchain4j.embedding-model.model-id (or "
                                    + "quarkus.inference4j.nlp.text-embedder.model-id) must be configured "
                                    + "when embedding-model is enabled"));

            SentenceTransformerEmbedder.Builder embedderBuilder = SentenceTransformerEmbedder.builder()
                    .modelSource(source)
                    .modelId(modelId);
            if (cfg.normalize()) {
                embedderBuilder.normalize();
            }
            cfg.dimensions().ifPresent(embedderBuilder::dimensions);
            cfg.maxLength().ifPresent(embedderBuilder::maxLength);
            cfg.stride().ifPresent(embedderBuilder::stride);

            Inference4jEmbeddingModel.Builder modelBuilder = Inference4jEmbeddingModel.builder()
                    .embedder(embedderBuilder.build())
                    .defaultInputType(parseInputType(cfg.defaultInputType()));
            cfg.queryPrefix().ifPresent(modelBuilder::queryPrefix);
            cfg.documentPrefix().ifPresent(modelBuilder::documentPrefix);
            cfg.dimension().ifPresent(modelBuilder::dimension);
            modelBuilder.modelName(cfg.responseModelName().filter(s -> !s.isBlank()).orElse(modelId));
            return modelBuilder.build();
        };
    }

    public Function<SyntheticCreationalContext<Inference4jPiiRedactor>, Inference4jPiiRedactor> piiRedactorFromZeroShotCreator() {
        return ctx -> {
            ZeroShotEntityRecognizer zeroShot = ctx.getInjectedReference(ZeroShotEntityRecognizer.class);
            PiiRedactorConfig cfg = lc4jConfig.getValue().piiRedactor();
            List<String> fallbackLabels = cfg.labels().orElse(List.of());
            NamedEntityRecognizer adapter = new NamedEntityRecognizer() {
                @Override
                public List<NamedEntity> recognize(String text) {
                    Object unwrapped = ClientProxy.unwrap(zeroShot);
                    if (unwrapped instanceof NamedEntityRecognizer ner) {
                        return ner.recognize(text);
                    }
                    if (!fallbackLabels.isEmpty()) {
                        return zeroShot.recognize(text, fallbackLabels);
                    }
                    throw new IllegalStateException(
                            "Configured ZeroShotEntityRecognizer does not implement NamedEntityRecognizer. "
                                    + "Set quarkus.inference4j.langchain4j.pii-redactor.labels or use "
                                    + "quarkus.inference4j.langchain4j.pii-redactor.source=named-entity-recognizer.");
                }

                @Override
                public void close() {
                    // The injected ZeroShotEntityRecognizer bean owns its lifecycle.
                }
            };
            return buildPiiRedactor(adapter, cfg);
        };
    }

    public Function<SyntheticCreationalContext<Inference4jPiiRedactor>, Inference4jPiiRedactor> piiRedactorFromNerCreator() {
        return ctx -> buildPiiRedactor(
                ctx.getInjectedReference(NamedEntityRecognizer.class),
                lc4jConfig.getValue().piiRedactor());
    }

    public Function<SyntheticCreationalContext<TextSegmentTransformer>, TextSegmentTransformer> textSegmentTransformerCreator() {
        return ctx -> ctx.getInjectedReference(Inference4jPiiRedactor.class).asTextSegmentTransformer();
    }

    public Function<SyntheticCreationalContext<Inference4jAudioDocumentParser>, Inference4jAudioDocumentParser> audioDocumentParserCreator() {
        return ctx -> {
            SpeechRecognizer recognizer = ctx.getInjectedReference(SpeechRecognizer.class);
            Inference4jAudioDocumentParser.Builder builder = Inference4jAudioDocumentParser.builder()
                    .recognizer(recognizer);
            lc4jConfig.getValue().audioDocumentParser().mergeSegments().ifPresent(builder::mergeSegments);
            return builder.build();
        };
    }

    private static Inference4jPiiRedactor buildPiiRedactor(NamedEntityRecognizer recognizer, PiiRedactorConfig cfg) {
        Inference4jPiiRedactor.Builder builder = Inference4jPiiRedactor.builder()
                .recognizer(recognizer);
        cfg.labels().filter(l -> !l.isEmpty()).ifPresent(builder::labels);
        cfg.minScore().ifPresent(builder::minScore);
        cfg.labelMinScores().forEach(builder::minScore);
        cfg.keepPatterns().ifPresent(patterns -> patterns.forEach(p -> builder.keep(Pattern.compile(p))));
        return builder.build();
    }

    private static EmbeddingInputType parseInputType(String value) {
        try {
            return EmbeddingInputType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new IllegalArgumentException(
                    "Unknown quarkus.inference4j.langchain4j.embedding-model.default-input-type '" + value
                            + "'. Supported: [QUERY, DOCUMENT]",
                    ex);
        }
    }
}
