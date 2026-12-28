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

import java.util.function.Function;
import java.util.function.Supplier;

import jakarta.inject.Singleton;

import org.jboss.jandex.ClassType;
import org.jboss.jandex.DotName;

import io.github.inference4j.audio.SpeechRecognizer;
import io.github.inference4j.genai.audio.WhisperSpeechModel;
import io.github.inference4j.genai.nlp.TextGenerator;
import io.github.inference4j.genai.vision.VisionLanguageModel;
import io.github.inference4j.generation.GenerativeTask;
import io.github.inference4j.model.ModelSource;
import io.quarkiverse.inference4j.genai.runtime.Inference4jGenaiRecorder;
import io.quarkiverse.inference4j.genai.runtime.config.Inference4jGenaiBuildTimeConfig;
import io.quarkiverse.inference4j.genai.runtime.config.Inference4jGenaiBuildTimeConfig.TaskToggle;
import io.quarkiverse.inference4j.runtime.config.Inference4jBuildTimeConfig;
import io.quarkus.arc.BeanDestroyer;
import io.quarkus.arc.SyntheticCreationalContext;
import io.quarkus.arc.deployment.SyntheticBeanBuildItem;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.annotations.ExecutionTime;
import io.quarkus.deployment.annotations.Record;
import io.quarkus.deployment.builditem.FeatureBuildItem;
import io.quarkus.deployment.pkg.NativeConfig;
import io.quarkus.runtime.configuration.ConfigurationException;

/**
 * Build-time processor registering synthetic CDI beans for {@code inference4j-genai} tasks (JVM-only in v1).
 */
public class Inference4jGenaiProcessor {

    public static final String CAPABILITY = "io.quarkiverse.inference4j.genai";
    private static final String FEATURE = "inference4j-genai";
    private static final ClassType MODEL_SOURCE_TYPE = ClassType.create(DotName.createSimple(ModelSource.class));

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    void registerGenaiBeans(
            NativeConfig nativeConfig,
            Inference4jBuildTimeConfig coreConfig,
            Inference4jGenaiBuildTimeConfig genaiConfig,
            Inference4jGenaiRecorder recorder,
            BuildProducer<SyntheticBeanBuildItem> beans) {
        boolean anyGenaiEnabled = genaiConfig.textGenerator().enabled()
                || genaiConfig.visionLanguage().enabled()
                || genaiConfig.whisper().enabled();
        validateNotNative(nativeConfig.enabled(), anyGenaiEnabled);
        validateSpeechRecognizerConflict(
                coreConfig.audio().speechRecognizer().enabled(),
                genaiConfig.whisper().enabled());

        boolean globalWarmup = coreConfig.warmup();

        // @Singleton is required because genai task classes have package-private constructors (no no-arg proxy ctor).
        registerIfEnabled(beans, genaiConfig.textGenerator(), globalWarmup, false,
                TextGenerator.class, recorder::textGeneratorCreator,
                TextGenerator.class, GenerativeTask.class, AutoCloseable.class);

        registerIfEnabled(beans, genaiConfig.visionLanguage(), globalWarmup, false,
                VisionLanguageModel.class, recorder::visionLanguageModelCreator,
                VisionLanguageModel.class, GenerativeTask.class, AutoCloseable.class);

        registerIfEnabled(beans, genaiConfig.whisper(), globalWarmup, true,
                WhisperSpeechModel.class, recorder::whisperSpeechModelCreator,
                WhisperSpeechModel.class, SpeechRecognizer.class, GenerativeTask.class, AutoCloseable.class);
    }

    static void validateNotNative(boolean nativeEnabled, boolean anyGenaiEnabled) {
        if (nativeEnabled && anyGenaiEnabled) {
            throw new ConfigurationException(
                    "quarkus-inference4j-genai is JVM-only in v1 (onnxruntime-genai has no native-image metadata). "
                            + "Disable quarkus.inference4j.genai.* tasks for native builds.");
        }
    }

    static void validateSpeechRecognizerConflict(boolean wav2vec2Enabled, boolean whisperEnabled) {
        if (wav2vec2Enabled && whisperEnabled) {
            throw new ConfigurationException(
                    "Both quarkus.inference4j.audio.speech-recognizer.enabled and quarkus.inference4j.genai.whisper.enabled "
                            + "are true, which registers two SpeechRecognizer beans. Enable only one of them.");
        }
    }

    private static <T> void registerIfEnabled(
            BuildProducer<SyntheticBeanBuildItem> beans,
            TaskToggle toggle,
            boolean globalWarmup,
            boolean injectModelSource,
            Class<T> beanClass,
            Supplier<Function<SyntheticCreationalContext<T>, T>> creatorSupplier,
            Class<?>... types) {
        if (!toggle.enabled()) {
            return;
        }
        SyntheticBeanBuildItem.ExtendedBeanConfigurator configurator = SyntheticBeanBuildItem.configure(beanClass)
                .types(types)
                .scope(Singleton.class)
                .defaultBean()
                .unremovable()
                .setRuntimeInit()
                .createWith(creatorSupplier.get())
                .destroyer(BeanDestroyer.AutoCloseableDestroyer.class);
        if (injectModelSource) {
            configurator.addInjectionPoint(MODEL_SOURCE_TYPE);
        }
        if (toggle.warmup().orElse(globalWarmup)) {
            configurator.startup();
        }
        beans.produce(configurator.done());
    }
}
