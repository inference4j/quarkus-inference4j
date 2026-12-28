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
package io.quarkiverse.inference4j.langchain4j.runtime;

import java.util.function.Function;

import dev.langchain4j.data.document.DocumentParser;
import io.github.inference4j.langchain4j.Inference4jOcrDocumentParser;
import io.github.inference4j.model.ModelSource;
import io.github.inference4j.vision.OcrPipeline;
import io.github.inference4j.vision.PaddleTextDetector;
import io.github.inference4j.vision.PaddleTextRecognizer;
import io.github.inference4j.vision.TextDetector;
import io.github.inference4j.vision.TextRecognizer;
import io.quarkiverse.inference4j.langchain4j.runtime.config.Inference4jLangChain4jRuntimeConfig;
import io.quarkus.arc.SyntheticCreationalContext;
import io.quarkus.runtime.RuntimeValue;
import io.quarkus.runtime.annotations.Recorder;

/**
 * Isolated recorder for {@code Inference4jOcrDocumentParser} so {@code java.awt.*} / {@code OcrPipeline}
 * classes are never referenced when OCR document parsing is disabled.
 */
@Recorder
public class Inference4jLangChain4jOcrRecorder {

    private final RuntimeValue<Inference4jLangChain4jRuntimeConfig> lc4jConfig;

    public Inference4jLangChain4jOcrRecorder(RuntimeValue<Inference4jLangChain4jRuntimeConfig> lc4jConfig) {
        this.lc4jConfig = lc4jConfig;
    }

    public Function<SyntheticCreationalContext<DocumentParser>, DocumentParser> ocrDocumentParserCreator() {
        return ctx -> {
            ModelSource source = ctx.getInjectedReference(ModelSource.class);
            TextDetector detector = PaddleTextDetector.small().modelSource(source).build();
            TextRecognizer recognizer;
            try {
                recognizer = PaddleTextRecognizer.small().modelSource(source).build();
            } catch (RuntimeException ex) {
                detector.close();
                throw ex;
            }
            OcrPipeline.Builder pipelineBuilder = OcrPipeline.builder()
                    .detector(detector)
                    .recognizer(recognizer);
            lc4jConfig.getValue().ocrDocumentParser().minConfidence().ifPresent(pipelineBuilder::minConfidence);
            return new Inference4jOcrDocumentParser(pipelineBuilder.build());
        };
    }
}
