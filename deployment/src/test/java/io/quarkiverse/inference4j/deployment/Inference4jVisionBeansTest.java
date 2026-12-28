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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.nio.file.Path;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.exception.ModelLoadException;
import io.github.inference4j.vision.DetrDetector;
import io.github.inference4j.vision.ImageClassifier;
import io.github.inference4j.vision.ObjectDetector;
import io.github.inference4j.vision.PoseDetector;
import io.github.inference4j.vision.TextDetector;
import io.quarkus.arc.ClientProxy;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jVisionBeansTest {

    private static final Path CACHE_DIR = StubModelCacheHelper.createTempCache("q-inf4j-vision-");

    static {
        StubModelCacheHelper.seedDetectorStub(CACHE_DIR, "inference4j/dfine-small-coco");
        StubModelCacheHelper.seedPoseStub(CACHE_DIR, "inference4j/rtmo-s-coco");
        StubModelCacheHelper.seedInvalidModel(CACHE_DIR, "acme/custom-resnet");
        StubModelCacheHelper.seedInvalidModel(CACHE_DIR, "acme/custom-craft");
    }

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar
                    .addClass(StubModelCacheHelper.class)
                    .addAsResource("detector-stub.onnx")
                    .addAsResource("pose-stub.onnx"))
            .overrideConfigKey("quarkus.inference4j.cache-dir", CACHE_DIR.toString())
            .overrideConfigKey("quarkus.inference4j.offline", "true")
            .overrideConfigKey("quarkus.inference4j.vision.image-classifier.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.vision.image-classifier.model-id", "acme/custom-resnet")
            .overrideConfigKey("quarkus.inference4j.vision.object-detector.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.vision.pose-detector.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.vision.text-detector.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.vision.text-detector.model-id", "acme/custom-craft");

    @Inject
    ImageClassifier imageClassifier;

    @Inject
    ObjectDetector objectDetector;

    @Inject
    PoseDetector poseDetector;

    @Inject
    TextDetector textDetector;

    @Test
    void visionBeansLoadLazilyAndWireConfiguredModels() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);

        assertThat(ClientProxy.unwrap(objectDetector)).isInstanceOf(DetrDetector.class);

        assertThat(poseDetector.detect(image)).hasSize(2);

        assertThatThrownBy(() -> imageClassifier.classify(image))
                .hasStackTraceContaining(ModelLoadException.class.getName() + ": Failed to load model from")
                .hasStackTraceContaining("models--acme--custom-resnet")
                .hasStackTraceContaining("ResNetClassifier$Builder");

        assertThatThrownBy(() -> textDetector.detect(image))
                .hasStackTraceContaining(ModelLoadException.class.getName() + ": Failed to load model from")
                .hasStackTraceContaining("models--acme--custom-craft")
                .hasStackTraceContaining("CraftTextDetector$Builder");
    }
}
