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
package io.quarkiverse.inference4j.runtime.vision;

import java.util.function.Function;

import io.github.inference4j.model.ModelSource;
import io.github.inference4j.vision.CraftTextDetector;
import io.github.inference4j.vision.DetrDetector;
import io.github.inference4j.vision.ImageClassifier;
import io.github.inference4j.vision.ObjectDetector;
import io.github.inference4j.vision.PoseDetector;
import io.github.inference4j.vision.ResNetClassifier;
import io.github.inference4j.vision.RtmoPoseDetector;
import io.github.inference4j.vision.TextDetector;
import io.github.inference4j.vision.Yolo26Detector;
import io.github.inference4j.vision.YoloV8Detector;
import io.quarkiverse.inference4j.runtime.config.Inference4jRuntimeConfig;
import io.quarkiverse.inference4j.runtime.config.Inference4jRuntimeConfig.ObjectDetectorConfig;
import io.quarkiverse.inference4j.runtime.config.Inference4jRuntimeConfig.PoseDetectorConfig;
import io.quarkus.arc.SyntheticCreationalContext;
import io.quarkus.runtime.RuntimeValue;
import io.quarkus.runtime.annotations.Recorder;

/**
 * Isolated runtime recorder for vision task beans so {@code java.awt.*} and vision classes are never
 * referenced by generated startup bytecode when vision tasks are disabled.
 */
@Recorder
public class Inference4jVisionRecorder {

    static final String DEFAULT_IMAGE_CLASSIFIER_MODEL_ID = "inference4j/resnet50-v1-7";
    static final String DEFAULT_DETR_MODEL_ID = "inference4j/dfine-small-coco";
    static final String DEFAULT_YOLOV8_MODEL_ID = "inference4j/yolov8n";
    static final String DEFAULT_YOLO26_MODEL_ID = "inference4j/yolo26n";
    static final String DEFAULT_POSE_DETECTOR_MODEL_ID = "inference4j/rtmo-s-coco";
    static final String DEFAULT_TEXT_DETECTOR_MODEL_ID = "inference4j/craft-mlt-25k";

    private final RuntimeValue<Inference4jRuntimeConfig> runtimeConfig;

    public Inference4jVisionRecorder(RuntimeValue<Inference4jRuntimeConfig> runtimeConfig) {
        this.runtimeConfig = runtimeConfig;
    }

    public Function<SyntheticCreationalContext<ImageClassifier>, ImageClassifier> imageClassifierCreator() {
        return ctx -> {
            ModelSource source = ctx.getInjectedReference(ModelSource.class);
            String modelId = nonBlankOrDefault(
                    runtimeConfig.getValue().vision().imageClassifier().modelId().orElse(null),
                    DEFAULT_IMAGE_CLASSIFIER_MODEL_ID);
            return ResNetClassifier.builder()
                    .modelSource(source)
                    .modelId(modelId)
                    .build();
        };
    }

    public Function<SyntheticCreationalContext<ObjectDetector>, ObjectDetector> objectDetectorCreator() {
        return ctx -> {
            ModelSource source = ctx.getInjectedReference(ModelSource.class);
            ObjectDetectorConfig cfg = runtimeConfig.getValue().vision().objectDetector();
            return switch (cfg.architecture()) {
                case DETR -> DetrDetector.builder()
                        .modelSource(source)
                        .modelId(nonBlankOrDefault(cfg.modelId().orElse(null), DEFAULT_DETR_MODEL_ID))
                        .build();
                case YOLOV8 -> YoloV8Detector.builder()
                        .modelSource(source)
                        .modelId(nonBlankOrDefault(cfg.modelId().orElse(null), DEFAULT_YOLOV8_MODEL_ID))
                        .build();
                case YOLO26 -> Yolo26Detector.builder()
                        .modelSource(source)
                        .modelId(nonBlankOrDefault(cfg.modelId().orElse(null), DEFAULT_YOLO26_MODEL_ID))
                        .build();
            };
        };
    }

    public Function<SyntheticCreationalContext<PoseDetector>, PoseDetector> poseDetectorCreator() {
        return ctx -> {
            ModelSource source = ctx.getInjectedReference(ModelSource.class);
            PoseDetectorConfig cfg = runtimeConfig.getValue().vision().poseDetector();
            RtmoPoseDetector.Builder builder = RtmoPoseDetector.builder()
                    .modelSource(source)
                    .modelId(nonBlankOrDefault(cfg.modelId().orElse(null), DEFAULT_POSE_DETECTOR_MODEL_ID));
            cfg.confidenceThreshold().ifPresent(builder::confidenceThreshold);
            return builder.build();
        };
    }

    public Function<SyntheticCreationalContext<TextDetector>, TextDetector> textDetectorCreator() {
        return ctx -> {
            ModelSource source = ctx.getInjectedReference(ModelSource.class);
            String modelId = nonBlankOrDefault(
                    runtimeConfig.getValue().vision().textDetector().modelId().orElse(null),
                    DEFAULT_TEXT_DETECTOR_MODEL_ID);
            return CraftTextDetector.builder()
                    .modelSource(source)
                    .modelId(modelId)
                    .build();
        };
    }

    private static String nonBlankOrDefault(String value, String fallback) {
        return (value != null && !value.isBlank()) ? value : fallback;
    }
}
