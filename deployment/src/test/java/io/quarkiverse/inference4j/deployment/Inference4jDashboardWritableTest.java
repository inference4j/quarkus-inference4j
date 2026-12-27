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

import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.when;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.model.HuggingFaceModelSource;
import io.github.inference4j.model.ResolvedModel;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jDashboardWritableTest {

    private static final String REPO = "inference4j/bge-reranker-v2-m3";
    private static final Path CACHE_DIR = StubModelCacheHelper.createTempCache("q-inf4j-dash-rw-");

    static {
        StubModelCacheHelper.seedBgeReranker(CACHE_DIR, REPO);
        try (ResolvedModel ignored = HuggingFaceModelSource.builder()
                .cacheDir(CACHE_DIR)
                .offline(true)
                .build()
                .open(REPO, List.of("model.onnx", "tokenizer.json"))) {
            // seeded
        }
    }

    @RegisterExtension
    static final QuarkusUnitTest TEST = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar
                    .addClass(StubModelCacheHelper.class)
                    .addClass(ZeroAgeModelSourceProducer.class)
                    .addAsResource("reranker-stub.onnx"))
            .overrideConfigKey("quarkus.inference4j.dashboard.enabled", "true")
            .overrideConfigKey("quarkus.inference4j.dashboard.read-only", "false")
            .overrideConfigKey("quarkus.inference4j.dashboard.path", "models-ui");

    @Test
    void customPathAllowsPruneAndEvict() {
        when().get("/q/models-ui/api/info")
                .then()
                .statusCode(200)
                .body("readOnly", equalTo(false));

        when().post("/q/models-ui/api/cache/prune")
                .then()
                .statusCode(200)
                .body("removed", notNullValue())
                .body("freedBytes", notNullValue());

        given().queryParam("repo", REPO)
                .queryParam("revision", "")
                .when().delete("/q/models-ui/api/cache/model")
                .then()
                .statusCode(400);

        given().queryParam("repo", REPO)
                .when().delete("/q/models-ui/api/cache/model")
                .then()
                .statusCode(200)
                .body("removed", hasSize(1));

        given().queryParam("repo", REPO)
                .when().delete("/q/models-ui/api/cache/model")
                .then()
                .statusCode(404);
    }

    @Singleton
    static class ZeroAgeModelSourceProducer {

        @Produces
        @Singleton
        HuggingFaceModelSource modelSource() {
            return HuggingFaceModelSource.builder()
                    .cacheDir(CACHE_DIR)
                    .offline(true)
                    .minimumSnapshotAge(Duration.ZERO)
                    .build();
        }
    }
}
