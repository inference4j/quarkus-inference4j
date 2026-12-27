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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.model.ModelSource;
import io.github.inference4j.model.ResolvedModel;
import io.github.inference4j.nlp.NamedEntityRecognizer;
import io.github.inference4j.nlp.SearchReranker;
import io.github.inference4j.nlp.TextClassifier;
import io.github.inference4j.nlp.ZeroShotEntityRecognizer;
import io.github.inference4j.phonemizer.Phonemizer;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jLazyAndPresetsTest {

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar.addClass(RecordingModelSourceProducer.class))
            .overrideConfigKey("quarkus.inference4j.nlp.text-classifier.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.nlp.search-reranker.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.nlp.named-entity-recognizer.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.nlp.zero-shot-entity-recognizer.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.nlp.zero-shot-entity-recognizer.preset", "small")
            .overrideConfigKey("quarkus.inference4j.audio.speech-synthesizer.enabled", "true");

    @Inject
    TextClassifier textClassifier;

    @Inject
    SearchReranker searchReranker;

    @Inject
    NamedEntityRecognizer namedEntityRecognizer;

    @Inject
    ZeroShotEntityRecognizer zeroShotEntityRecognizer;

    @Inject
    Phonemizer phonemizer;

    @Test
    void defaultBeansStayLazyAndResolveExpectedRepos() {
        assertThat(RecordingModelSourceProducer.REQUESTED_MODELS).isEmpty();

        assertThatThrownBy(() -> textClassifier.classify("hello"))
                .hasStackTraceContaining("inference4j/distilbert-base-uncased-finetuned-sst-2-english");
        assertThatThrownBy(() -> searchReranker.score("q", "d"))
                .hasStackTraceContaining("inference4j/ms-marco-MiniLM-L-6-v2");
        assertThatThrownBy(() -> namedEntityRecognizer.recognize("Alice"))
                .hasStackTraceContaining("inference4j/distilbert-NER");
        assertThatThrownBy(() -> zeroShotEntityRecognizer.recognize("Alice", List.of("person")))
                .hasStackTraceContaining("inference4j/gliner-small-v2.1");
        assertThatThrownBy(() -> phonemizer.phonemize("hello"))
                .hasStackTraceContaining("inference4j/g2p-en-us");

        assertThat(RecordingModelSourceProducer.REQUESTED_MODELS).containsExactly(
                "inference4j/distilbert-base-uncased-finetuned-sst-2-english",
                "inference4j/ms-marco-MiniLM-L-6-v2",
                "inference4j/distilbert-NER",
                "inference4j/gliner-small-v2.1",
                "inference4j/g2p-en-us");
    }

    @Singleton
    static class RecordingModelSourceProducer {

        static final List<String> REQUESTED_MODELS = new CopyOnWriteArrayList<>();

        @Produces
        @Singleton
        ModelSource recordingModelSource() {
            return new ModelSource() {
                @Override
                public Path resolve(String modelId) {
                    REQUESTED_MODELS.add(modelId);
                    throw new IllegalStateException("stop:" + modelId);
                }

                @Override
                public Path resolve(String modelId, List<String> requiredFiles) {
                    REQUESTED_MODELS.add(modelId);
                    throw new IllegalStateException("stop:" + modelId);
                }

                @Override
                public ResolvedModel open(String modelId, List<String> requiredFiles) {
                    REQUESTED_MODELS.add(modelId);
                    throw new IllegalStateException("stop:" + modelId);
                }
            };
        }
    }
}
