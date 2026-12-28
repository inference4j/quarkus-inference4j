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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.audio.SpeechRecognizer;
import io.github.inference4j.genai.audio.WhisperSpeechModel;
import io.github.inference4j.genai.nlp.TextGenerator;
import io.github.inference4j.genai.vision.VisionLanguageModel;
import io.quarkus.arc.Arc;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jGenaiBeansTest {

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .overrideConfigKey("quarkus.inference4j.genai.text-generator.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.genai.text-generator.model", "gpt-5")
            .overrideConfigKey("quarkus.inference4j.genai.vision-language.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.genai.vision-language.model", "llava")
            .overrideConfigKey("quarkus.inference4j.genai.whisper.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.genai.whisper.task", "summarize");

    @Test
    void enabledGenaiBeansAreLazyAndValidateConfigOnFirstUse() {
        assertThat(Arc.container().beanManager().getBeans(TextGenerator.class)).hasSize(1);
        assertThat(Arc.container().beanManager().getBeans(VisionLanguageModel.class)).hasSize(1);
        assertThat(Arc.container().beanManager().getBeans(WhisperSpeechModel.class)).hasSize(1);
        assertThat(Arc.container().beanManager().getBeans(SpeechRecognizer.class)).hasSize(1);

        assertThatThrownBy(() -> Arc.container().instance(TextGenerator.class).get())
                .hasStackTraceContaining("gpt-5")
                .hasStackTraceContaining("phi-3-mini");

        assertThatThrownBy(() -> Arc.container().instance(VisionLanguageModel.class).get())
                .hasStackTraceContaining("llava")
                .hasStackTraceContaining("qwen3-vl-2b");

        assertThatThrownBy(() -> Arc.container().instance(WhisperSpeechModel.class).get())
                .hasStackTraceContaining("summarize")
                .hasStackTraceContaining("transcribe, translate");
    }
}
