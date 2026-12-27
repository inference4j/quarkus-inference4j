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

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.dashboard.ModelCacheService;
import io.github.inference4j.model.HuggingFaceModelSource;
import io.github.inference4j.model.ModelCache;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jModelCacheTest {

    private static final Path CACHE_DIR = StubModelCacheHelper.createTempCache("q-inf4j-cache-");

    static {
        StubModelCacheHelper.seedBgeReranker(CACHE_DIR, "inference4j/bge-reranker-v2-m3");
    }

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar
                    .addClass(StubModelCacheHelper.class)
                    .addAsResource("reranker-stub.onnx"))
            .overrideConfigKey("quarkus.inference4j.cache-dir", CACHE_DIR.toString())
            .overrideConfigKey("quarkus.inference4j.offline", "true");

    @Inject
    HuggingFaceModelSource modelSource;

    @Inject
    ModelCache modelCache;

    @Inject
    ModelCacheService modelCacheService;

    @Test
    void cacheDirAndOfflineModeAreApplied() {
        assertThat(modelCacheService).isNotNull();
        assertThat(modelCache).isSameAs(modelSource.cache());
        assertThat(modelSource.resolve("inference4j/bge-reranker-v2-m3",
                java.util.List.of("model.onnx", "tokenizer.json"))).startsWith(CACHE_DIR.normalize());
        assertThatThrownBy(() -> modelSource.resolve("inference4j/nonexistent-offline-model",
                java.util.List.of("model.onnx")))
                .isInstanceOf(RuntimeException.class);
    }
}
