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

import jakarta.enterprise.inject.literal.NamedLiteral;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.DocumentTransformer;
import dev.langchain4j.data.segment.TextSegmentTransformer;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.scoring.ScoringModel;
import io.github.inference4j.langchain4j.Inference4jPromptInjectionGuardrail;
import io.quarkus.arc.Arc;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jLangChain4jDefaultsTest {

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest();

    @Test
    void noAdapterBeansRegisteredByDefault() {
        assertThat(Arc.container().instance(Inference4jPromptInjectionGuardrail.class).isAvailable()).isFalse();
        assertThat(Arc.container().instance(EmbeddingModel.class).isAvailable()).isFalse();
        assertThat(Arc.container().instance(ScoringModel.class).isAvailable()).isFalse();
        assertThat(Arc.container().instance(DocumentTransformer.class).isAvailable()).isFalse();
        assertThat(Arc.container().instance(TextSegmentTransformer.class).isAvailable()).isFalse();
        assertThat(Arc.container().instance(DocumentParser.class, NamedLiteral.of("inference4j-audio")).isAvailable())
                .isFalse();
        assertThat(Arc.container().instance(DocumentParser.class, NamedLiteral.of("inference4j-ocr")).isAvailable())
                .isFalse();
    }
}
