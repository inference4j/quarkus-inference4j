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

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.vision.Classification;
import io.github.inference4j.vision.ImageClassifier;
import io.github.inference4j.vision.ObjectDetector;
import io.github.inference4j.vision.PoseDetector;
import io.github.inference4j.vision.YoloV8Detector;
import io.quarkus.arc.ClientProxy;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jVisionVariantsTest {

    private static final Path CACHE_DIR = StubModelCacheHelper.createTempCache("q-inf4j-vision-var-");

    static {
        StubModelCacheHelper.seedDetectorStub(CACHE_DIR, "inference4j/yolov8n");
        StubModelCacheHelper.seedPoseStub(CACHE_DIR, "inference4j/rtmo-s-coco");
    }

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar
                    .addClass(StubModelCacheHelper.class)
                    .addClass(CustomImageClassifierProducer.class)
                    .addAsResource("detector-stub.onnx")
                    .addAsResource("pose-stub.onnx"))
            .overrideConfigKey("quarkus.inference4j.cache-dir", CACHE_DIR.toString())
            .overrideConfigKey("quarkus.inference4j.offline", "true")
            .overrideConfigKey("quarkus.inference4j.vision.image-classifier.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.vision.object-detector.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.vision.object-detector.architecture", "yolov8")
            .overrideConfigKey("quarkus.inference4j.vision.pose-detector.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.vision.pose-detector.confidence-threshold", "0.85");

    @Inject
    ImageClassifier imageClassifier;

    @Inject
    ObjectDetector objectDetector;

    @Inject
    PoseDetector poseDetector;

    @Test
    void yolov8ThresholdAndCustomOverrideApply() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);

        assertThat(objectDetector.detect(image)).isNotNull();
        assertThat(ClientProxy.unwrap(objectDetector)).isInstanceOf(YoloV8Detector.class);

        // Stub scores its two people 0.9 and 0.8; threshold 0.85 keeps only 1.
        assertThat(poseDetector.detect(image)).hasSize(1);

        assertThat(imageClassifier.classify(image))
                .extracting(Classification::label)
                .containsExactly("custom");
    }

    @ApplicationScoped
    static class CustomImageClassifierProducer {

        @Produces
        ImageClassifier imageClassifier() {
            return new ImageClassifier() {
                @Override
                public List<Classification> classify(BufferedImage image) {
                    return List.of(new Classification("custom", 0, 1.0f));
                }

                @Override
                public List<Classification> classify(BufferedImage image, int topK) {
                    return classify(image);
                }

                @Override
                public List<Classification> classify(Path imagePath) {
                    return List.of(new Classification("custom", 0, 1.0f));
                }

                @Override
                public List<Classification> classify(Path imagePath, int topK) {
                    return classify(imagePath);
                }

                @Override
                public void close() {
                }
            };
        }
    }
}
