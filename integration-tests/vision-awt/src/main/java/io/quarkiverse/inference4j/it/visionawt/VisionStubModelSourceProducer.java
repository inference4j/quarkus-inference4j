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
package io.quarkiverse.inference4j.it.visionawt;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Stream;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import io.github.inference4j.model.HuggingFaceModelSource;

@Singleton
public class VisionStubModelSourceProducer {

    private Path cacheDir;

    @Produces
    @Singleton
    HuggingFaceModelSource modelSource() {
        try {
            cacheDir = Files.createTempDirectory("inf4j-it-vision-awt-");
            Path dir = Files.createDirectories(cacheDir.resolve("inference4j/rtmo-s-coco"));
            try (InputStream in = VisionStubModelSourceProducer.class.getResourceAsStream("/stubs/pose-stub.onnx")) {
                if (in == null) {
                    throw new IllegalStateException("Missing classpath resource: /stubs/pose-stub.onnx");
                }
                Files.copy(in, dir.resolve("model.onnx"), StandardCopyOption.REPLACE_EXISTING);
            }
            return HuggingFaceModelSource.builder()
                    .cacheDir(cacheDir)
                    .offline(true)
                    .build();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @PreDestroy
    void cleanup() {
        if (cacheDir == null || !Files.exists(cacheDir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(cacheDir)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
            // best-effort test cleanup
        }
    }
}
