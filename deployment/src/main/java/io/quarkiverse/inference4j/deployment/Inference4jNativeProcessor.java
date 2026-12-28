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

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import io.quarkiverse.inference4j.runtime.config.Inference4jBuildTimeConfig;
import io.quarkiverse.inference4j.runtime.config.Inference4jBuildTimeConfig.VisionBuildConfig;
import io.quarkus.deployment.Capabilities;
import io.quarkus.deployment.Capability;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.ExtensionSslNativeSupportBuildItem;
import io.quarkus.deployment.builditem.nativeimage.JniRuntimeAccessBuildItem;
import io.quarkus.deployment.builditem.nativeimage.NativeImageResourceBuildItem;
import io.quarkus.deployment.builditem.nativeimage.NativeImageResourcePatternsBuildItem;
import io.quarkus.deployment.builditem.nativeimage.RuntimeInitializedClassBuildItem;
import io.quarkus.deployment.builditem.nativeimage.RuntimeInitializedPackageBuildItem;
import io.quarkus.deployment.pkg.NativeConfig;
import io.quarkus.deployment.pkg.builditem.CurateOutcomeBuildItem;
import io.quarkus.runtime.configuration.ConfigurationException;

/**
 * Configures GraalVM / Mandrel Native Image metadata for ONNX Runtime 1.32.0 and {@code inference4j-core}.
 */
public class Inference4jNativeProcessor {

    private static final String FEATURE = "inference4j";
    private static final Pattern PLATFORM_PATTERN = Pattern.compile("^[a-z0-9_-]+$");

    @BuildStep
    ExtensionSslNativeSupportBuildItem enableSsl() {
        // HuggingFaceModelSource downloads models over HTTPS via java.net.http.HttpClient.
        return new ExtensionSslNativeSupportBuildItem(FEATURE);
    }

    @BuildStep
    void runtimeInitialization(
            BuildProducer<RuntimeInitializedPackageBuildItem> packages,
            BuildProducer<RuntimeInitializedClassBuildItem> classes) {
        // ai.onnxruntime.* static initializers call OnnxRuntime.init() and hold native C pointers.
        packages.produce(new RuntimeInitializedPackageBuildItem("ai.onnxruntime"));
        // Vision and image-preprocessing packages hold static java.awt.Color and sun.awt.SunHints$Value fields
        // (YoloV8Detector, Yolo26Detector, ImageAnnotator, Interpolation), which are runtime-init in Mandrel.
        packages.produce(new RuntimeInitializedPackageBuildItem("io.github.inference4j.vision"));
        packages.produce(new RuntimeInitializedPackageBuildItem("io.github.inference4j.preprocessing.image"));
        // Holds a lazy static singleton whose constructor creates java.net.http.HttpClient.
        classes.produce(new RuntimeInitializedClassBuildItem("io.github.inference4j.model.HuggingFaceModelSource"));
    }

    @BuildStep
    void registerJniAndResources(
            NativeConfig nativeConfig,
            Inference4jBuildTimeConfig buildConfig,
            Capabilities capabilities,
            CurateOutcomeBuildItem curateOutcome,
            BuildProducer<JniRuntimeAccessBuildItem> jni,
            BuildProducer<NativeImageResourceBuildItem> resources,
            BuildProducer<NativeImageResourcePatternsBuildItem> patterns) {
        VisionBuildConfig vision = buildConfig.vision();
        boolean visionEnabled = vision.imageClassifier().enabled()
                || vision.objectDetector().enabled()
                || vision.poseDetector().enabled()
                || vision.textDetector().enabled();
        boolean hasAwt = curateOutcome.getApplicationModel().getRuntimeDependencies().stream()
                .anyMatch(dep -> "io.quarkus".equals(dep.getGroupId())
                        && "quarkus-awt".equals(dep.getArtifactId()));
        validateVisionAwt(nativeConfig.enabled(), visionEnabled, hasAwt);

        // Exact JNI callback types referenced by libonnxruntime4j_jni (ORT 1.32.0).
        jni.produce(new JniRuntimeAccessBuildItem(true, true, true,
                "ai.onnxruntime.OrtException",
                "ai.onnxruntime.TensorInfo",
                "ai.onnxruntime.MapInfo",
                "ai.onnxruntime.SequenceInfo",
                "ai.onnxruntime.NodeInfo",
                "ai.onnxruntime.ValueInfo",
                "ai.onnxruntime.OnnxValue",
                "[Lai.onnxruntime.OnnxValue;",
                "ai.onnxruntime.OnnxTensor",
                "ai.onnxruntime.OnnxSparseTensor",
                "ai.onnxruntime.OnnxMap",
                "ai.onnxruntime.OnnxSequence",
                "ai.onnxruntime.OnnxModelMetadata",
                "ai.onnxruntime.OrtSession$SessionOptions$EpContextDataReadCallback",
                "ai.onnxruntime.OrtSession$SessionOptions$EpContextDataReadCallbackRegistration",
                "ai.onnxruntime.OrtModelCompilationOptions$EpContextDataWriteCallback",
                "java.lang.String",
                "[Ljava.lang.String;"));

        if (shouldIncludeVisionLabels(visionEnabled, hasAwt)) {
            resources.produce(new NativeImageResourceBuildItem("imagenet-labels.txt", "coco-labels.txt"));
        }

        String platformDir = resolveTargetOrtPlatform(
                buildConfig.nativeImage().platform(),
                nativeConfig.isExplicitContainerBuild(),
                System.getProperty("os.name", ""),
                System.getProperty("os.arch", ""));
        patterns.produce(NativeImageResourcePatternsBuildItem.builder()
                .includePattern("ai/onnxruntime/native/" + Pattern.quote(platformDir) + "/[^/]+\\.(so|dylib|dll)")
                .excludeGlob("**/*.dSYM/**")
                .build());

        if (capabilities.isPresent(Capability.VERTX_HTTP) && buildConfig.dashboard().enabled()) {
            patterns.produce(NativeImageResourcePatternsBuildItem.builder()
                    .includeGlob("io/github/inference4j/dashboard/static/**")
                    .build());
        }
    }

    static boolean shouldIncludeVisionLabels(boolean visionEnabled, boolean hasAwt) {
        return visionEnabled || hasAwt;
    }

    static void validateVisionAwt(boolean nativeEnabled, boolean visionEnabled, boolean hasAwt) {
        if (nativeEnabled && visionEnabled && !hasAwt) {
            throw new ConfigurationException(
                    "Vision tasks use java.awt.image.BufferedImage and ImageIO. "
                            + "Add 'io.quarkus:quarkus-awt' to your dependencies for native builds, "
                            + "and ensure 'freetype', 'fontconfig', 'expat', and 'libstdc++' are installed in your runtime container.");
        }
    }

    static String resolveTargetOrtPlatform(
            Optional<String> override,
            boolean containerBuild,
            String osName,
            String osArch) {
        if (override.isPresent() && !override.get().isBlank()) {
            String trimmed = override.get().trim();
            if (!PLATFORM_PATTERN.matcher(trimmed).matches()) {
                throw new ConfigurationException(
                        "Invalid quarkus.inference4j.native-image.platform value '" + trimmed
                                + "': expected lowercase alphanumeric, '-' or '_' (e.g. linux-x64, linux-aarch64, osx-aarch64)");
            }
            return trimmed;
        }
        String os = containerBuild ? "linux" : detectOs(osName);
        String arch = detectArch(osArch);
        return os + "-" + arch;
    }

    private static String detectOs(String osName) {
        String lower = osName.toLowerCase(Locale.ROOT);
        if (lower.contains("mac") || lower.contains("darwin")) {
            return "osx";
        }
        if (lower.contains("win")) {
            return "win";
        }
        return "linux";
    }

    private static String detectArch(String osArch) {
        String lower = osArch.toLowerCase(Locale.ROOT);
        if ("aarch64".equals(lower) || "arm64".equals(lower)) {
            return "aarch64";
        }
        if ("amd64".equals(lower) || "x86_64".equals(lower)) {
            return "x64";
        }
        return lower;
    }
}
