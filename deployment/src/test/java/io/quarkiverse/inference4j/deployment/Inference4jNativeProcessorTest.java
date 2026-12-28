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
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.quarkus.deployment.builditem.nativeimage.RuntimeInitializedClassBuildItem;
import io.quarkus.deployment.builditem.nativeimage.RuntimeInitializedPackageBuildItem;
import io.quarkus.runtime.configuration.ConfigurationException;

class Inference4jNativeProcessorTest {

    @Test
    void resolvesTargetOrtPlatform() {
        assertThat(Inference4jNativeProcessor.resolveTargetOrtPlatform(
                Optional.of("linux-x64"), false, "Mac OS X", "aarch64"))
                .isEqualTo("linux-x64");
        assertThat(Inference4jNativeProcessor.resolveTargetOrtPlatform(
                Optional.of("  osx-aarch64  "), true, "Linux", "amd64"))
                .isEqualTo("osx-aarch64");
        assertThat(Inference4jNativeProcessor.resolveTargetOrtPlatform(
                Optional.empty(), true, "Mac OS X", "aarch64"))
                .isEqualTo("linux-aarch64");
        assertThat(Inference4jNativeProcessor.resolveTargetOrtPlatform(
                Optional.empty(), true, "Linux", "amd64"))
                .isEqualTo("linux-x64");
        assertThat(Inference4jNativeProcessor.resolveTargetOrtPlatform(
                Optional.empty(), false, "Mac OS X", "aarch64"))
                .isEqualTo("osx-aarch64");
        assertThat(Inference4jNativeProcessor.resolveTargetOrtPlatform(
                Optional.empty(), false, "Windows 11", "amd64"))
                .isEqualTo("win-x64");
        assertThat(Inference4jNativeProcessor.resolveTargetOrtPlatform(
                Optional.empty(), false, "Linux", "x86_64"))
                .isEqualTo("linux-x64");
    }

    @Test
    void rejectsInvalidPlatformOverride() {
        assertThatThrownBy(() -> Inference4jNativeProcessor.resolveTargetOrtPlatform(
                Optional.of("../linux-x64"), false, "Linux", "amd64"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("quarkus.inference4j.native-image.platform");
    }

    @Test
    void validatesVisionAwtRequirement() {
        assertThatCode(() -> Inference4jNativeProcessor.validateVisionAwt(false, true, false)).doesNotThrowAnyException();
        assertThatCode(() -> Inference4jNativeProcessor.validateVisionAwt(true, false, false)).doesNotThrowAnyException();
        assertThatCode(() -> Inference4jNativeProcessor.validateVisionAwt(true, true, true)).doesNotThrowAnyException();

        assertThatThrownBy(() -> Inference4jNativeProcessor.validateVisionAwt(true, true, false))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("quarkus-awt")
                .hasMessageContaining("freetype")
                .hasMessageContaining("libstdc++");
    }

    @Test
    void defersOrtVisionAndHttpClientToRuntimeInitialization() {
        List<String> packages = new ArrayList<>();
        List<String> classes = new ArrayList<>();
        new Inference4jNativeProcessor().runtimeInitialization(
                (RuntimeInitializedPackageBuildItem item) -> packages.add(item.getPackageName()),
                (RuntimeInitializedClassBuildItem item) -> classes.add(item.getClassName()));

        assertThat(packages).containsExactlyInAnyOrder(
                "ai.onnxruntime",
                "io.github.inference4j.vision",
                "io.github.inference4j.preprocessing.image");
        assertThat(classes).containsExactly("io.github.inference4j.model.HuggingFaceModelSource");
    }

    @Test
    void includesVisionLabelsWhenVisionEnabledOrAwtPresent() {
        assertThat(Inference4jNativeProcessor.shouldIncludeVisionLabels(false, false)).isFalse();
        assertThat(Inference4jNativeProcessor.shouldIncludeVisionLabels(true, false)).isTrue();
        assertThat(Inference4jNativeProcessor.shouldIncludeVisionLabels(false, true)).isTrue();
        assertThat(Inference4jNativeProcessor.shouldIncludeVisionLabels(true, true)).isTrue();
    }
}
