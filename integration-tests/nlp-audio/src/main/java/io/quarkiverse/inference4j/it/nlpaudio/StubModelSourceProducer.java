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
package io.quarkiverse.inference4j.it.nlpaudio;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Stream;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import io.github.inference4j.model.HuggingFaceModelSource;

@Singleton
public class StubModelSourceProducer {

    private static final String SPECIAL_TOKEN = """
            {"id": %d, "content": "%s", "single_word": false, "lstrip": false, "rstrip": false, \
            "normalized": false, "special": true}""";

    private static final String BGE_TOKENIZER = """
            {
              "version": "1.0",
              "added_tokens": [%s, %s, %s, %s],
              "normalizer": null,
              "pre_tokenizer": {"type": "Metaspace", "replacement": "\u2581", "prepend_scheme": "always", "split": true},
              "post_processor": {
                "type": "TemplateProcessing",
                "single": [{"SpecialToken": {"id": "<s>", "type_id": 0}}, {"Sequence": {"id": "A", "type_id": 0}},
                           {"SpecialToken": {"id": "</s>", "type_id": 0}}],
                "pair": [{"SpecialToken": {"id": "<s>", "type_id": 0}}, {"Sequence": {"id": "A", "type_id": 0}},
                         {"SpecialToken": {"id": "</s>", "type_id": 0}}, {"SpecialToken": {"id": "</s>", "type_id": 0}},
                         {"Sequence": {"id": "B", "type_id": 0}}, {"SpecialToken": {"id": "</s>", "type_id": 0}}],
                "special_tokens": {
                  "</s>": {"id": "</s>", "ids": [2], "tokens": ["</s>"]},
                  "<s>": {"id": "<s>", "ids": [0], "tokens": ["<s>"]}
                }
              },
              "model": {"type": "Unigram", "unk_id": 3, "byte_fallback": false, "vocab": [
                ["<s>", 0.0], ["<pad>", 0.0], ["</s>", 0.0], ["<unk>", 0.0], ["\u2581a", -1.0], ["\u2581b", -1.0],
                ["\u2581c", -1.0], ["\u2581d", -1.0], ["\u2581e", -1.0], ["\u2581f", -1.0]]}
            }
            """.formatted(
            SPECIAL_TOKEN.formatted(0, "<s>"),
            SPECIAL_TOKEN.formatted(1, "<pad>"),
            SPECIAL_TOKEN.formatted(2, "</s>"),
            SPECIAL_TOKEN.formatted(3, "<unk>"));

    private Path cacheDir;

    @Produces
    @Singleton
    HuggingFaceModelSource modelSource() {
        try {
            cacheDir = Files.createTempDirectory("inf4j-it-nlp-audio-");
            seedReranker(cacheDir, "inference4j/bge-reranker-v2-m3");
            seedVad(cacheDir, "inference4j/silero-vad");
            seedWav2Vec2(cacheDir, "inference4j/wav2vec2-base-960h");
            return HuggingFaceModelSource.builder()
                    .cacheDir(cacheDir)
                    .offline(true)
                    .build();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @PreDestroy
    void cleanup() {
        if (cacheDir == null || !Files.exists(cacheDir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(cacheDir)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
            // best-effort test cleanup
        }
    }

    private static void seedReranker(Path cacheDir, String modelId) throws IOException {
        Path dir = Files.createDirectories(cacheDir.resolve(modelId));
        copyResource("/stubs/reranker-stub.onnx", dir.resolve("model.onnx"));
        Files.writeString(dir.resolve("tokenizer.json"), BGE_TOKENIZER, StandardCharsets.UTF_8);
    }

    private static void seedVad(Path cacheDir, String modelId) throws IOException {
        Path dir = Files.createDirectories(cacheDir.resolve(modelId));
        copyResource("/stubs/silero-vad.onnx", dir.resolve("model.onnx"));
    }

    private static void seedWav2Vec2(Path cacheDir, String modelId) throws IOException {
        Path dir = Files.createDirectories(cacheDir.resolve(modelId));
        copyResource("/stubs/wav2vec2-abc.onnx", dir.resolve("model.onnx"));
        Files.writeString(dir.resolve("vocab.json"),
                "{\"<pad>\": 0, \"a\": 1, \"b\": 2, \"c\": 3, \"|\": 4}",
                StandardCharsets.UTF_8);
    }

    private static void copyResource(String resource, Path target) throws IOException {
        try (InputStream in = StubModelSourceProducer.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing classpath resource: " + resource);
            }
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
