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
package io.quarkiverse.inference4j.genai.runtime;

import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import io.github.inference4j.genai.ModelSources;
import io.github.inference4j.genai.audio.WhisperSpeechModel;
import io.github.inference4j.genai.audio.WhisperTask;
import io.github.inference4j.genai.nlp.TextGenerator;
import io.github.inference4j.genai.vision.VisionLanguageModel;
import io.github.inference4j.generation.GenerativeModel;
import io.github.inference4j.model.ModelSource;
import io.quarkiverse.inference4j.genai.runtime.config.Inference4jGenaiRuntimeConfig;
import io.quarkiverse.inference4j.genai.runtime.config.Inference4jGenaiRuntimeConfig.TextGeneratorConfig;
import io.quarkiverse.inference4j.genai.runtime.config.Inference4jGenaiRuntimeConfig.VisionLanguageConfig;
import io.quarkiverse.inference4j.genai.runtime.config.Inference4jGenaiRuntimeConfig.WhisperConfig;
import io.quarkus.arc.SyntheticCreationalContext;
import io.quarkus.runtime.RuntimeValue;
import io.quarkus.runtime.annotations.Recorder;

/**
 * Runtime recorder supplying synthetic CDI bean factories for {@code inference4j-genai} tasks.
 */
@Recorder
public class Inference4jGenaiRecorder {

    public static final Map<String, Supplier<GenerativeModel>> TEXT_MODELS = Map.of(
            "phi-3-mini", ModelSources::phi3Mini,
            "phi-4-mini", ModelSources::phi4Mini,
            "deepseek-r1-1.5b", ModelSources::deepSeekR1_1_5B,
            "qwen3-0.6b", ModelSources::qwen3_0_6B,
            "smollm3-3b", ModelSources::smolLM3_3B);

    public static final Map<String, Supplier<GenerativeModel>> VISION_MODELS = Map.of(
            "phi-3.5-vision", ModelSources::phi3Vision,
            "qwen3-vl-2b", ModelSources::qwen3Vl2B);

    private final RuntimeValue<Inference4jGenaiRuntimeConfig> runtimeConfig;

    public Inference4jGenaiRecorder(RuntimeValue<Inference4jGenaiRuntimeConfig> runtimeConfig) {
        this.runtimeConfig = runtimeConfig;
    }

    public Function<SyntheticCreationalContext<TextGenerator>, TextGenerator> textGeneratorCreator() {
        return ctx -> {
            TextGeneratorConfig cfg = runtimeConfig.getValue().textGenerator();
            TextGenerator.Builder builder = TextGenerator.builder()
                    .model(preset(TEXT_MODELS, cfg.model(), "quarkus.inference4j.genai.text-generator.model"));
            cfg.maxLength().ifPresent(builder::maxLength);
            cfg.maxNewTokens().ifPresent(builder::maxNewTokens);
            cfg.temperature().ifPresent(builder::temperature);
            cfg.topK().ifPresent(builder::topK);
            cfg.topP().ifPresent(builder::topP);
            cfg.repetitionPenalty().ifPresent(builder::repetitionPenalty);
            cfg.intraOpThreads().ifPresent(builder::intraOpThreads);
            return builder.build();
        };
    }

    public Function<SyntheticCreationalContext<VisionLanguageModel>, VisionLanguageModel> visionLanguageModelCreator() {
        return ctx -> {
            VisionLanguageConfig cfg = runtimeConfig.getValue().visionLanguage();
            VisionLanguageModel.Builder builder = VisionLanguageModel.builder()
                    .model(preset(VISION_MODELS, cfg.model(), "quarkus.inference4j.genai.vision-language.model"));
            cfg.maxLength().ifPresent(builder::maxLength);
            cfg.temperature().ifPresent(builder::temperature);
            cfg.topK().ifPresent(builder::topK);
            cfg.topP().ifPresent(builder::topP);
            cfg.intraOpThreads().ifPresent(builder::intraOpThreads);
            return builder.build();
        };
    }

    public Function<SyntheticCreationalContext<WhisperSpeechModel>, WhisperSpeechModel> whisperSpeechModelCreator() {
        return ctx -> {
            ModelSource source = ctx.getInjectedReference(ModelSource.class);
            WhisperConfig cfg = runtimeConfig.getValue().whisper();
            WhisperSpeechModel.Builder builder = WhisperSpeechModel.builder()
                    .modelSource(source)
                    .modelId(cfg.modelId())
                    .language(cfg.language())
                    .task(whisperTask(cfg.task()));
            cfg.maxLength().ifPresent(builder::maxLength);
            cfg.temperature().ifPresent(builder::temperature);
            cfg.topK().ifPresent(builder::topK);
            cfg.topP().ifPresent(builder::topP);
            cfg.intraOpThreads().ifPresent(builder::intraOpThreads);
            return builder.build();
        };
    }

    public static GenerativeModel preset(Map<String, Supplier<GenerativeModel>> presets, String name, String property) {
        Supplier<GenerativeModel> preset = name != null ? presets.get(name.toLowerCase(Locale.ROOT)) : null;
        if (preset == null) {
            throw new IllegalArgumentException("Unknown " + property + " '" + name + "'. Supported: "
                    + presets.keySet().stream().sorted().toList()
                    + ". For other models, define your own bean.");
        }
        return preset.get();
    }

    public static WhisperTask whisperTask(String task) {
        try {
            return WhisperTask.valueOf(task.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new IllegalArgumentException(
                    "Unknown quarkus.inference4j.genai.whisper.task '" + task + "'. Supported: [transcribe, translate]", ex);
        }
    }
}
