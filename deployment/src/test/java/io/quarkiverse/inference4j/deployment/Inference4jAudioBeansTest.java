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

import io.github.inference4j.audio.SpeechRecognizer;
import io.github.inference4j.audio.SpeechSynthesizer;
import io.github.inference4j.audio.VoiceActivityDetector;
import io.github.inference4j.phonemizer.Phonemizer;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jAudioBeansTest {

    private static final Path CACHE_DIR = StubModelCacheHelper.createTempCache("q-inf4j-audio-");

    static {
        StubModelCacheHelper.seedKittenTts(CACHE_DIR, "inference4j/kitten-tts-2-nano-en");
        StubModelCacheHelper.seedSileroVad(CACHE_DIR, "inference4j/silero-vad");
        StubModelCacheHelper.seedWav2Vec2(CACHE_DIR, "inference4j/wav2vec2-base-960h");
    }

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar
                    .addClass(IdentityPhonemizerProducer.class)
                    .addClass(StubModelCacheHelper.class)
                    .addAsResource("kitten-stub.onnx")
                    .addAsResource("silero-vad.onnx")
                    .addAsResource("wav2vec2-abc.onnx"))
            .overrideConfigKey("quarkus.inference4j.cache-dir", CACHE_DIR.toString())
            .overrideConfigKey("quarkus.inference4j.offline", "true")
            .overrideConfigKey("quarkus.inference4j.audio.speech-recognizer.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.audio.vad.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.audio.speech-synthesizer.enabled", "true");

    @Inject
    SpeechRecognizer speechRecognizer;

    @Inject
    VoiceActivityDetector vad;

    @Inject
    SpeechSynthesizer speechSynthesizer;

    @Inject
    Phonemizer phonemizer;

    @Test
    void audioBeansLoadAndRunThroughCdiProxies() {
        assertThat(phonemizer.phonemize("ab")).isEqualTo("ab");

        // Kitten stub: "ab" framed as [5, 1, 2, 10, 5], style row 4 of "alpha" (0.04) + 0.001 for id 1
        assertThat(speechSynthesizer.synthesize("ab").samples()[12]).isCloseTo(0.041f, within(1e-6f));

        assertThat(vad.detect(new float[16000], 16000)).isEmpty();
        assertThat(speechRecognizer.transcribe(new float[16000], 16000).text()).isEqualTo("abc");
    }

    @ApplicationScoped
    static class IdentityPhonemizerProducer {

        @Produces
        Phonemizer phonemizer() {
            return text -> text;
        }
    }
}
