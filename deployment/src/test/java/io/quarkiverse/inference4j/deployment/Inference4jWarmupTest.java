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
import static org.assertj.core.api.Assertions.within;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.model.HuggingFaceModelSource;
import io.github.inference4j.model.ModelSource;
import io.github.inference4j.model.ResolvedModel;
import io.github.inference4j.nlp.SearchReranker;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jWarmupTest {

    private static final Path CACHE_DIR = StubModelCacheHelper.createTempCache("q-inf4j-warmup-");

    static {
        StubModelCacheHelper.seedBgeReranker(CACHE_DIR, "inference4j/bge-reranker-v2-m3");
    }

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar
                    .addClass(CountingModelSourceProducer.class)
                    .addClass(StubModelCacheHelper.class)
                    .addAsResource("reranker-stub.onnx"))
            .overrideConfigKey("quarkus.inference4j.offline", "true")
            .overrideConfigKey("quarkus.inference4j.nlp.search-reranker.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.nlp.search-reranker.model", "bge")
            .overrideConfigKey("quarkus.inference4j.nlp.search-reranker.warmup", "true");

    @Inject
    SearchReranker searchReranker;

    @Test
    void warmupInitializesBeanAtStartup() {
        assertThat(CountingModelSourceProducer.OPEN_COUNT.get()).isGreaterThanOrEqualTo(1);
        float expected = (float) (1.0 / (1.0 + Math.exp(-0.059)));
        assertThat(searchReranker.score("a", "b")).isCloseTo(expected, within(1e-5f));
    }

    @Singleton
    static class CountingModelSourceProducer {

        static final AtomicInteger OPEN_COUNT = new AtomicInteger();

        @Produces
        @Singleton
        ModelSource countingModelSource() {
            HuggingFaceModelSource delegate = HuggingFaceModelSource.builder()
                    .cacheDir(CACHE_DIR)
                    .offline(true)
                    .build();
            return new ModelSource() {
                @Override
                public Path resolve(String modelId) {
                    OPEN_COUNT.incrementAndGet();
                    return delegate.resolve(modelId);
                }

                @Override
                public Path resolve(String modelId, List<String> requiredFiles) {
                    OPEN_COUNT.incrementAndGet();
                    return delegate.resolve(modelId, requiredFiles);
                }

                @Override
                public ResolvedModel open(String modelId, List<String> requiredFiles) {
                    OPEN_COUNT.incrementAndGet();
                    return delegate.open(modelId, requiredFiles);
                }
            };
        }
    }
}
