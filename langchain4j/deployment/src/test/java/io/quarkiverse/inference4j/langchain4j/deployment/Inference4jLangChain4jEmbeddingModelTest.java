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
package io.quarkiverse.inference4j.langchain4j.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import dev.langchain4j.model.embedding.EmbeddingModel;
import io.github.inference4j.exception.ModelLoadException;
import io.quarkiverse.langchain4j.ModelName;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jLangChain4jEmbeddingModelTest {

    private static final Path CACHE_DIR = seedInvalidEmbedder();

    private static Path seedInvalidEmbedder() {
        try {
            Path cache = Files.createDirectories(Path.of("target", "test-model-cache", "q-inf4j-lc4j-emb-").toAbsolutePath());
            Path hub = cache.resolve("hub/models--acme--custom-embedder");
            if (Files.exists(hub)) {
                try (Stream<Path> paths = Files.walk(hub)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                        Files.delete(path);
                    }
                }
            }
            Path model = Files.createDirectories(cache.resolve("acme/custom-embedder"));
            Files.writeString(model.resolve("model.onnx"), "not an onnx model", StandardCharsets.UTF_8);
            Files.writeString(model.resolve("vocab.txt"), "[PAD]\n[UNK]\n[CLS]\n[SEP]\n", StandardCharsets.UTF_8);
            return cache;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .overrideConfigKey("quarkus.inference4j.cache-dir", CACHE_DIR.toString())
            .overrideConfigKey("quarkus.inference4j.offline", "true")
            .overrideConfigKey("quarkus.inference4j.langchain4j.embedding-model.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.langchain4j.embedding-model.model-name", "local")
            .overrideConfigKey("quarkus.inference4j.langchain4j.embedding-model.model-id", "acme/custom-embedder")
            .overrideConfigKey("quarkus.inference4j.langchain4j.embedding-model.query-prefix", "query: ")
            .overrideConfigKey("quarkus.inference4j.langchain4j.embedding-model.document-prefix", "passage: ");

    @Inject
    @ModelName("local")
    EmbeddingModel embeddingModel;

    @Test
    void namedEmbeddingModelLoadsLazilyFromConfiguredModelId() {
        assertThat(embeddingModel).isNotNull();
        assertThatThrownBy(() -> embeddingModel.embed("hello"))
                .hasStackTraceContaining(ModelLoadException.class.getName() + ": Failed to load model from")
                .hasStackTraceContaining("models--acme--custom-embedder")
                .hasStackTraceContaining("SentenceTransformerEmbedder$Builder");
    }
}
