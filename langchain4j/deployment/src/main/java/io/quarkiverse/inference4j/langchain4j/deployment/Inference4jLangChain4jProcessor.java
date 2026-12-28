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

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import org.jboss.jandex.AnnotationInstance;
import org.jboss.jandex.ClassType;
import org.jboss.jandex.DotName;

import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.DocumentTransformer;
import dev.langchain4j.data.segment.TextSegmentTransformer;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.scoring.ScoringModel;
import io.github.inference4j.audio.SpeechRecognizer;
import io.github.inference4j.langchain4j.Inference4jAudioDocumentParser;
import io.github.inference4j.langchain4j.Inference4jPiiRedactor;
import io.github.inference4j.langchain4j.Inference4jPromptInjectionGuardrail;
import io.github.inference4j.langchain4j.Inference4jScoringModel;
import io.github.inference4j.model.ModelSource;
import io.github.inference4j.nlp.NamedEntityRecognizer;
import io.github.inference4j.nlp.PromptInjectionDetector;
import io.github.inference4j.nlp.SearchReranker;
import io.github.inference4j.nlp.ZeroShotEntityRecognizer;
import io.quarkiverse.inference4j.langchain4j.runtime.Inference4jLangChain4jGenaiRecorder;
import io.quarkiverse.inference4j.langchain4j.runtime.Inference4jLangChain4jOcrRecorder;
import io.quarkiverse.inference4j.langchain4j.runtime.Inference4jLangChain4jRecorder;
import io.quarkiverse.inference4j.langchain4j.runtime.config.Inference4jLangChain4jBuildTimeConfig;
import io.quarkiverse.inference4j.langchain4j.runtime.config.Inference4jLangChain4jBuildTimeConfig.AdapterToggle;
import io.quarkiverse.inference4j.langchain4j.runtime.config.Inference4jLangChain4jBuildTimeConfig.PiiRecognizerSource;
import io.quarkiverse.inference4j.runtime.config.Inference4jBuildTimeConfig;
import io.quarkiverse.langchain4j.ModelName;
import io.quarkiverse.langchain4j.deployment.items.ChatModelProviderCandidateBuildItem;
import io.quarkiverse.langchain4j.deployment.items.EmbeddingModelProviderCandidateBuildItem;
import io.quarkiverse.langchain4j.deployment.items.ScoringModelProviderCandidateBuildItem;
import io.quarkiverse.langchain4j.deployment.items.SelectedChatModelProviderBuildItem;
import io.quarkiverse.langchain4j.deployment.items.SelectedEmbeddingModelCandidateBuildItem;
import io.quarkiverse.langchain4j.deployment.items.SelectedScoringModelProviderBuildItem;
import io.quarkus.arc.BeanDestroyer;
import io.quarkus.arc.SyntheticCreationalContext;
import io.quarkus.arc.deployment.SyntheticBeanBuildItem;
import io.quarkus.deployment.Capabilities;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.annotations.ExecutionTime;
import io.quarkus.deployment.annotations.Record;
import io.quarkus.deployment.builditem.FeatureBuildItem;
import io.quarkus.deployment.builditem.IndexDependencyBuildItem;
import io.quarkus.deployment.pkg.NativeConfig;
import io.quarkus.deployment.pkg.builditem.CurateOutcomeBuildItem;
import io.quarkus.runtime.configuration.ConfigurationException;

/**
 * Build-time processor registering synthetic CDI beans for {@code inference4j-langchain4j} adapters.
 */
public class Inference4jLangChain4jProcessor {

    private static final String FEATURE = "inference4j-langchain4j";
    private static final String PROVIDER_NAME = "inference4j";
    private static final String DEFAULT_CONFIG_NAME = "<default>";
    private static final String GENAI_CAPABILITY = "io.quarkiverse.inference4j.genai";
    private static final int MIN_ORT_MAJOR = 1;
    private static final int MIN_ORT_MINOR = 32;
    private static final int MIN_ORT_PATCH = 0;

    private static final DotName NAMED_QUALIFIER = DotName.createSimple(Named.class.getName());
    private static final DotName MODEL_NAME_QUALIFIER = DotName.createSimple(ModelName.class.getName());
    private static final DotName TEXT_GENERATOR_DOT_NAME = DotName
            .createSimple("io.github.inference4j.genai.nlp.TextGenerator");
    private static final ClassType MODEL_SOURCE_TYPE = ClassType.create(DotName.createSimple(ModelSource.class));
    private static final ClassType PROMPT_INJECTION_TYPE = ClassType
            .create(DotName.createSimple(PromptInjectionDetector.class));
    private static final ClassType SEARCH_RERANKER_TYPE = ClassType.create(DotName.createSimple(SearchReranker.class));
    private static final ClassType ZERO_SHOT_NER_TYPE = ClassType.create(DotName.createSimple(ZeroShotEntityRecognizer.class));
    private static final ClassType NER_TYPE = ClassType.create(DotName.createSimple(NamedEntityRecognizer.class));
    private static final ClassType PII_REDACTOR_TYPE = ClassType.create(DotName.createSimple(Inference4jPiiRedactor.class));
    private static final ClassType SPEECH_RECOGNIZER_TYPE = ClassType.create(DotName.createSimple(SpeechRecognizer.class));
    private static final ClassType TEXT_GENERATOR_TYPE = ClassType.create(TEXT_GENERATOR_DOT_NAME);

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    IndexDependencyBuildItem indexInference4jLangChain4j() {
        // Required so quarkus-langchain4j AiServicesProcessor can resolve @InputGuardrails classes in Jandex.
        return new IndexDependencyBuildItem("io.github.inference4j", "inference4j-langchain4j");
    }

    @BuildStep
    void registerProviderCandidates(
            Inference4jLangChain4jBuildTimeConfig lc4jConfig,
            BuildProducer<EmbeddingModelProviderCandidateBuildItem> embeddingCandidates,
            BuildProducer<ScoringModelProviderCandidateBuildItem> scoringCandidates,
            BuildProducer<ChatModelProviderCandidateBuildItem> chatCandidates) {
        // BeansProcessor inspects BeanDiscoveryFinishedBuildItem before RUNTIME_INIT synthetic beans exist.
        if (lc4jConfig.embeddingModel().enabled()) {
            embeddingCandidates.produce(new EmbeddingModelProviderCandidateBuildItem(PROVIDER_NAME));
        }
        if (lc4jConfig.scoringModel().enabled()) {
            scoringCandidates.produce(new ScoringModelProviderCandidateBuildItem(PROVIDER_NAME));
        }
        if (lc4jConfig.chatModel().enabled()) {
            chatCandidates.produce(new ChatModelProviderCandidateBuildItem(PROVIDER_NAME));
        }
    }

    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    void registerAdapters(
            NativeConfig nativeConfig,
            CurateOutcomeBuildItem curateOutcome,
            Inference4jBuildTimeConfig coreConfig,
            Inference4jLangChain4jBuildTimeConfig lc4jConfig,
            List<SelectedEmbeddingModelCandidateBuildItem> selectedEmbeddings,
            List<SelectedScoringModelProviderBuildItem> selectedScorers,
            Inference4jLangChain4jRecorder recorder,
            BuildProducer<SyntheticBeanBuildItem> beans) {
        curateOutcome.getApplicationModel().getRuntimeDependencies().stream()
                .filter(dep -> "com.microsoft.onnxruntime".equals(dep.getGroupId())
                        && "onnxruntime".equals(dep.getArtifactId()))
                .findFirst()
                .ifPresent(dep -> validateOnnxRuntimeVersion(dep.getVersion()));

        boolean hasAwt = curateOutcome.getApplicationModel().getRuntimeDependencies().stream()
                .anyMatch(dep -> "io.quarkus".equals(dep.getGroupId())
                        && "quarkus-awt".equals(dep.getArtifactId()));
        validateOcrAwt(nativeConfig.enabled(), lc4jConfig.ocrDocumentParser().enabled(), hasAwt);

        boolean globalWarmup = coreConfig.warmup();

        // Wrapper beans injecting core task beans deliberately omit AutoCloseableDestroyer so the underlying
        // core bean owns close() and native resources are released exactly once.
        registerSingletonAdapter(beans, lc4jConfig.promptInjectionGuardrail(), globalWarmup,
                Inference4jPromptInjectionGuardrail.class, PROMPT_INJECTION_TYPE,
                recorder::promptInjectionGuardrailCreator,
                Inference4jPromptInjectionGuardrail.class, InputGuardrail.class);

        boolean scoringSelected = selectedScorers.stream()
                .filter(item -> DEFAULT_CONFIG_NAME.equals(item.getConfigName()))
                .allMatch(item -> item.getProvider() == null || PROVIDER_NAME.equals(item.getProvider()));
        if (scoringSelected) {
            registerSingletonAdapter(beans, lc4jConfig.scoringModel(), globalWarmup,
                    Inference4jScoringModel.class, SEARCH_RERANKER_TYPE,
                    recorder::scoringModelCreator,
                    Inference4jScoringModel.class, ScoringModel.class);
        }

        if (lc4jConfig.piiRedactor().enabled()) {
            boolean warmupPii = lc4jConfig.piiRedactor().warmup().orElse(globalWarmup);
            boolean useZeroShot = lc4jConfig.piiRedactor().source() == PiiRecognizerSource.ZERO_SHOT;
            SyntheticBeanBuildItem.ExtendedBeanConfigurator redactor = SyntheticBeanBuildItem
                    .configure(Inference4jPiiRedactor.class)
                    .types(Inference4jPiiRedactor.class, DocumentTransformer.class)
                    .scope(Singleton.class)
                    .defaultBean()
                    .unremovable()
                    .setRuntimeInit()
                    .addInjectionPoint(useZeroShot ? ZERO_SHOT_NER_TYPE : NER_TYPE)
                    .createWith(useZeroShot ? recorder.piiRedactorFromZeroShotCreator() : recorder.piiRedactorFromNerCreator());
            if (warmupPii) {
                redactor.startup();
            }
            beans.produce(redactor.done());

            beans.produce(SyntheticBeanBuildItem.configure(TextSegmentTransformer.class)
                    .types(TextSegmentTransformer.class)
                    .scope(Singleton.class)
                    .defaultBean()
                    .unremovable()
                    .setRuntimeInit()
                    .addInjectionPoint(PII_REDACTOR_TYPE)
                    .createWith(recorder.textSegmentTransformerCreator())
                    .done());
        }

        String embeddingConfigName = normalizeConfigName(lc4jConfig.embeddingModel().modelName());
        boolean embeddingSelected = selectedEmbeddings.stream()
                .filter(item -> embeddingConfigName.equals(item.getConfigName()))
                .allMatch(item -> item.getProvider() == null || PROVIDER_NAME.equals(item.getProvider()));
        if (lc4jConfig.embeddingModel().enabled() && embeddingSelected) {
            SyntheticBeanBuildItem.ExtendedBeanConfigurator embedding = SyntheticBeanBuildItem
                    .configure(EmbeddingModel.class)
                    .types(EmbeddingModel.class)
                    .scope(ApplicationScoped.class)
                    .defaultBean()
                    .unremovable()
                    .setRuntimeInit()
                    .addInjectionPoint(MODEL_SOURCE_TYPE)
                    .createWith(recorder.embeddingModelCreator())
                    .destroyer(BeanDestroyer.AutoCloseableDestroyer.class);
            lc4jConfig.embeddingModel().modelName()
                    .filter(s -> !s.isBlank())
                    .ifPresent(name -> embedding.addQualifier(
                            AnnotationInstance.builder(MODEL_NAME_QUALIFIER).add("value", name).build()));
            if (lc4jConfig.embeddingModel().warmup().orElse(globalWarmup)) {
                embedding.startup();
            }
            beans.produce(embedding.done());
        }

        if (lc4jConfig.audioDocumentParser().enabled()) {
            SyntheticBeanBuildItem.ExtendedBeanConfigurator audio = SyntheticBeanBuildItem
                    .configure(Inference4jAudioDocumentParser.class)
                    .types(Inference4jAudioDocumentParser.class, DocumentParser.class)
                    .scope(Singleton.class)
                    .defaultBean()
                    .unremovable()
                    .setRuntimeInit()
                    .addQualifier(AnnotationInstance.builder(NAMED_QUALIFIER).add("value", "inference4j-audio").build())
                    .addInjectionPoint(SPEECH_RECOGNIZER_TYPE)
                    .createWith(recorder.audioDocumentParserCreator());
            if (lc4jConfig.audioDocumentParser().warmup().orElse(globalWarmup)) {
                audio.startup();
            }
            beans.produce(audio.done());
        }
    }

    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    void registerOcrDocumentParser(
            Inference4jBuildTimeConfig coreConfig,
            Inference4jLangChain4jBuildTimeConfig lc4jConfig,
            Inference4jLangChain4jOcrRecorder ocrRecorder,
            BuildProducer<SyntheticBeanBuildItem> beans) {
        if (!lc4jConfig.ocrDocumentParser().enabled()) {
            return;
        }
        SyntheticBeanBuildItem.ExtendedBeanConfigurator ocr = SyntheticBeanBuildItem
                .configure(DocumentParser.class)
                .types(DocumentParser.class)
                .scope(ApplicationScoped.class)
                .defaultBean()
                .unremovable()
                .setRuntimeInit()
                .addQualifier(AnnotationInstance.builder(NAMED_QUALIFIER).add("value", "inference4j-ocr").build())
                .addInjectionPoint(MODEL_SOURCE_TYPE)
                .createWith(ocrRecorder.ocrDocumentParserCreator())
                .destroyer(BeanDestroyer.AutoCloseableDestroyer.class);
        if (lc4jConfig.ocrDocumentParser().warmup().orElse(coreConfig.warmup())) {
            ocr.startup();
        }
        beans.produce(ocr.done());
    }

    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    void registerGenaiChatModels(
            Capabilities capabilities,
            Inference4jBuildTimeConfig coreConfig,
            Inference4jLangChain4jBuildTimeConfig lc4jConfig,
            List<SelectedChatModelProviderBuildItem> selectedChatModels,
            Inference4jLangChain4jGenaiRecorder genaiRecorder,
            BuildProducer<SyntheticBeanBuildItem> beans) {
        if (!lc4jConfig.chatModel().enabled()) {
            return;
        }
        String chatConfigName = normalizeConfigName(lc4jConfig.chatModel().modelName());
        boolean chatSelected = selectedChatModels.stream()
                .filter(item -> chatConfigName.equals(item.getConfigName()))
                .allMatch(item -> item.getProvider() == null || PROVIDER_NAME.equals(item.getProvider()));
        if (!chatSelected) {
            return;
        }
        if (!capabilities.isPresent(GENAI_CAPABILITY)) {
            throw new ConfigurationException(
                    "quarkus.inference4j.langchain4j.chat-model.enabled=true requires "
                            + "'io.quarkiverse.inference4j:quarkus-inference4j-genai' on the classpath.");
        }
        boolean warmup = lc4jConfig.chatModel().warmup().orElse(coreConfig.warmup());
        SyntheticBeanBuildItem.ExtendedBeanConfigurator chat = SyntheticBeanBuildItem
                .configure(ChatModel.class)
                .types(ChatModel.class)
                .scope(Singleton.class)
                .defaultBean()
                .unremovable()
                .setRuntimeInit()
                .addInjectionPoint(TEXT_GENERATOR_TYPE)
                .createWith(genaiRecorder.chatModelCreator());
        SyntheticBeanBuildItem.ExtendedBeanConfigurator streaming = SyntheticBeanBuildItem
                .configure(StreamingChatModel.class)
                .types(StreamingChatModel.class)
                .scope(Singleton.class)
                .defaultBean()
                .unremovable()
                .setRuntimeInit()
                .addInjectionPoint(TEXT_GENERATOR_TYPE)
                .createWith(genaiRecorder.streamingChatModelCreator());
        lc4jConfig.chatModel().modelName()
                .filter(s -> !s.isBlank())
                .ifPresent(name -> {
                    AnnotationInstance qualifier = AnnotationInstance.builder(MODEL_NAME_QUALIFIER)
                            .add("value", name)
                            .build();
                    chat.addQualifier(qualifier);
                    streaming.addQualifier(qualifier);
                });
        if (warmup) {
            chat.startup();
            streaming.startup();
        }
        beans.produce(chat.done());
        beans.produce(streaming.done());
    }

    static void validateOnnxRuntimeVersion(String version) {
        if (version == null || version.isBlank()) {
            return;
        }
        String trimmed = version.trim();
        int plus = trimmed.indexOf('+');
        if (plus >= 0) {
            trimmed = trimmed.substring(0, plus);
        }
        int dash = trimmed.indexOf('-');
        boolean preRelease = dash >= 0;
        String numeric = preRelease ? trimmed.substring(0, dash) : trimmed;
        int[] parts = parseNumericVersion(numeric);
        if (parts == null) {
            return;
        }
        int cmp = compareVersion(parts, MIN_ORT_MAJOR, MIN_ORT_MINOR, MIN_ORT_PATCH);
        if (cmp < 0 || (cmp == 0 && preRelease)) {
            throw new ConfigurationException(
                    "Detected com.microsoft.onnxruntime:onnxruntime version " + version
                            + ", which is older than the required 1.32.0. "
                            + "Import 'io.quarkiverse.inference4j:quarkus-inference4j-bom' before quarkus-langchain4j-bom "
                            + "and avoid pulling older onnxruntime transitively (for example via quarkus-langchain4j-easy-rag).");
        }
    }

    private static String normalizeConfigName(Optional<String> modelName) {
        return modelName.filter(s -> !s.isBlank()).orElse(DEFAULT_CONFIG_NAME);
    }

    static void validateOcrAwt(boolean nativeEnabled, boolean ocrEnabled, boolean hasAwt) {
        if (nativeEnabled && ocrEnabled && !hasAwt) {
            throw new ConfigurationException(
                    "quarkus.inference4j.langchain4j.ocr-document-parser uses ImageIO / java.awt.image.BufferedImage. "
                            + "Add 'io.quarkus:quarkus-awt' to your dependencies for native builds, "
                            + "and ensure 'freetype', 'fontconfig', 'expat', and 'libstdc++' are installed in your runtime container.");
        }
    }

    private static <T> void registerSingletonAdapter(
            BuildProducer<SyntheticBeanBuildItem> beans,
            AdapterToggle toggle,
            boolean globalWarmup,
            Class<T> beanClass,
            ClassType injectionType,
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
                .addInjectionPoint(injectionType)
                .createWith(creatorSupplier.get());
        if (toggle.warmup().orElse(globalWarmup)) {
            configurator.startup();
        }
        beans.produce(configurator.done());
    }

    private static int[] parseNumericVersion(String numeric) {
        String[] segments = numeric.split("\\.");
        if (segments.length < 2) {
            return null;
        }
        try {
            int major = Integer.parseInt(segments[0]);
            int minor = Integer.parseInt(segments[1]);
            int patch = segments.length >= 3 ? Integer.parseInt(segments[2]) : 0;
            return new int[] { major, minor, patch };
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static int compareVersion(int[] actual, int major, int minor, int patch) {
        if (actual[0] != major) {
            return Integer.compare(actual[0], major);
        }
        if (actual[1] != minor) {
            return Integer.compare(actual[1], minor);
        }
        return Integer.compare(actual[2], patch);
    }
}
