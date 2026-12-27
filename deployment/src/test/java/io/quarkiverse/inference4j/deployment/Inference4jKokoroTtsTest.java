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

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.audio.SpeechSynthesizer;
import io.github.inference4j.phonemizer.Phonemizer;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jKokoroTtsTest {

    private static final Path CACHE_DIR = StubModelCacheHelper.createTempCache("q-inf4j-kokoro-");

    static {
        StubModelCacheHelper.seedKokoroTts(CACHE_DIR, "inference4j/kokoro-82m-v1.0");
    }

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar
                    .addClass(IdentityPhonemizerProducer.class)
                    .addClass(StubModelCacheHelper.class)
                    .addAsResource("kokoro-stub.onnx"))
            .overrideConfigKey("quarkus.inference4j.cache-dir", CACHE_DIR.toString())
            .overrideConfigKey("quarkus.inference4j.offline", "true")
            .overrideConfigKey("quarkus.inference4j.audio.speech-synthesizer.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.audio.speech-synthesizer.model", "kokoro")
            .overrideConfigKey("quarkus.inference4j.audio.speech-synthesizer.voice", "bm_beta")
            .overrideConfigKey("quarkus.inference4j.audio.speech-synthesizer.speed", "2.0")
            .overrideConfigKey("quarkus.inference4j.audio.speech-synthesizer.max-chunk-phonemes", "4");

    @Inject
    SpeechSynthesizer speechSynthesizer;

    @Test
    void kokoroPresetAppliesVoiceAndSpeed() {
        // Kokoro stub: (style[0] + 0.001 * id) * speed. "ab" -> len=2, style row 1 of bm_beta (0.51), id=1, speed=2.0
        float[] samples = speechSynthesizer.synthesize("ab").samples();
        assertThat(samples[4]).isCloseTo((0.51f + 0.001f) * 2.0f, within(1e-5f));
    }

    @ApplicationScoped
    static class IdentityPhonemizerProducer {

        @Produces
        Phonemizer phonemizer() {
            return text -> text;
        }
    }
}
