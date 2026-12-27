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

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.model.ModelSource;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jNativePathTest {

    private static final String ORT_NATIVE_PATH = "onnxruntime.native.path";
    private static final Path CUSTOM_NATIVE_DIR = Path.of("target", "ort-native").toAbsolutePath();

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar.addClass(CustomModelSourceProducer.class))
            .overrideConfigKey("quarkus.inference4j.native-library-path", CUSTOM_NATIVE_DIR.toString());

    @AfterAll
    static void clearProperty() {
        System.clearProperty(ORT_NATIVE_PATH);
    }

    @Test
    void nativeLibraryPathIsAppliedEagerlyEvenWithCustomModelSource() {
        assertThat(System.getProperty(ORT_NATIVE_PATH)).isEqualTo(CUSTOM_NATIVE_DIR.toString());
    }

    @Singleton
    static class CustomModelSourceProducer {

        @Produces
        @Singleton
        ModelSource customModelSource() {
            return Path::of;
        }
    }
}
