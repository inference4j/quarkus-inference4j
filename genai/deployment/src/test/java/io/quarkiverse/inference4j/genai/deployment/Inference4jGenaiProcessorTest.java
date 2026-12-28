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
package io.quarkiverse.inference4j.genai.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import io.github.inference4j.genai.audio.WhisperTask;
import io.quarkiverse.inference4j.genai.runtime.Inference4jGenaiRecorder;
import io.quarkus.runtime.configuration.ConfigurationException;

class Inference4jGenaiProcessorTest {

    @Test
    void validatesNativeExclusion() {
        assertThatCode(() -> Inference4jGenaiProcessor.validateNotNative(false, true)).doesNotThrowAnyException();
        assertThatCode(() -> Inference4jGenaiProcessor.validateNotNative(true, false)).doesNotThrowAnyException();
        assertThatThrownBy(() -> Inference4jGenaiProcessor.validateNotNative(true, true))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("JVM-only");
    }

    @Test
    void validatesSpeechRecognizerConflict() {
        assertThatCode(() -> Inference4jGenaiProcessor.validateSpeechRecognizerConflict(true, false))
                .doesNotThrowAnyException();
        assertThatCode(() -> Inference4jGenaiProcessor.validateSpeechRecognizerConflict(false, true))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> Inference4jGenaiProcessor.validateSpeechRecognizerConflict(true, true))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("SpeechRecognizer");
    }

    @Test
    void resolvesPresetsAndWhisperTask() {
        assertThat(Inference4jGenaiRecorder.preset(
                Inference4jGenaiRecorder.TEXT_MODELS, "phi-3-mini", "test.model")).isNotNull();
        assertThatThrownBy(() -> Inference4jGenaiRecorder.preset(
                Inference4jGenaiRecorder.TEXT_MODELS, "gpt-5", "quarkus.inference4j.genai.text-generator.model"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gpt-5")
                .hasMessageContaining("deepseek-r1-1.5b")
                .hasMessageContaining("phi-3-mini");
        assertThatThrownBy(() -> Inference4jGenaiRecorder.preset(
                Inference4jGenaiRecorder.VISION_MODELS, "llava", "quarkus.inference4j.genai.vision-language.model"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("llava")
                .hasMessageContaining("phi-3.5-vision")
                .hasMessageContaining("qwen3-vl-2b");

        assertThat(Inference4jGenaiRecorder.whisperTask("transcribe")).isEqualTo(WhisperTask.TRANSCRIBE);
        assertThat(Inference4jGenaiRecorder.whisperTask("TRANSLATE")).isEqualTo(WhisperTask.TRANSLATE);
        assertThatThrownBy(() -> Inference4jGenaiRecorder.whisperTask("summarize"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("summarize")
                .hasMessageContaining("[transcribe, translate]");
    }
}
