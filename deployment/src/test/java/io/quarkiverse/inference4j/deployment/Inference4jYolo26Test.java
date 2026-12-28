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

import java.nio.file.Path;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.vision.ObjectDetector;
import io.github.inference4j.vision.Yolo26Detector;
import io.quarkus.arc.ClientProxy;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jYolo26Test {

    private static final Path CACHE_DIR = StubModelCacheHelper.createTempCache("q-inf4j-yolo26-");

    static {
        StubModelCacheHelper.seedDetectorStub(CACHE_DIR, "inference4j/yolo26n");
    }

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar
                    .addClass(StubModelCacheHelper.class)
                    .addAsResource("detector-stub.onnx"))
            .overrideConfigKey("quarkus.inference4j.cache-dir", CACHE_DIR.toString())
            .overrideConfigKey("quarkus.inference4j.offline", "true")
            .overrideConfigKey("quarkus.inference4j.vision.object-detector.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.vision.object-detector.architecture", "yolo26");

    @Inject
    ObjectDetector objectDetector;

    @Test
    void yolo26ArchitectureBuildsYolo26Detector() {
        assertThat(ClientProxy.unwrap(objectDetector)).isInstanceOf(Yolo26Detector.class);
    }
}
