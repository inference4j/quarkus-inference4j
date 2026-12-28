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

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import io.quarkus.runtime.configuration.ConfigurationException;

class Inference4jLangChain4jProcessorTest {

    @Test
    void validatesOnnxRuntimeVersion() {
        assertThatCode(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("1.32")).doesNotThrowAnyException();
        assertThatCode(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("1.32.0")).doesNotThrowAnyException();
        assertThatCode(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("1.33.0")).doesNotThrowAnyException();
        assertThatCode(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("2.0.0")).doesNotThrowAnyException();
        assertThatCode(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion(null)).doesNotThrowAnyException();

        assertThatThrownBy(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("1.23.2"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("1.32.0")
                .hasMessageContaining("quarkus-inference4j-bom");
        assertThatThrownBy(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("1.31"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("1.31");
        assertThatThrownBy(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("1.31.9"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("1.31.9");
        assertThatThrownBy(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("1.24.0-rc1"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("1.24.0-rc1");
        assertThatThrownBy(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("1.32.0-rc1"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("1.32.0-rc1");
        assertThatThrownBy(() -> Inference4jLangChain4jProcessor.validateOnnxRuntimeVersion("1.31.0+build.1"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("1.31.0+build.1");
    }

    @Test
    void validatesOcrAwtRequirement() {
        assertThatCode(() -> Inference4jLangChain4jProcessor.validateOcrAwt(false, true, false)).doesNotThrowAnyException();
        assertThatCode(() -> Inference4jLangChain4jProcessor.validateOcrAwt(true, false, false)).doesNotThrowAnyException();
        assertThatCode(() -> Inference4jLangChain4jProcessor.validateOcrAwt(true, true, true)).doesNotThrowAnyException();

        assertThatThrownBy(() -> Inference4jLangChain4jProcessor.validateOcrAwt(true, true, false))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("quarkus-awt")
                .hasMessageContaining("libstdc++");
    }
}
