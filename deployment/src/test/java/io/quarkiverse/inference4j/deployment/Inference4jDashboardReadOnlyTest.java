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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.github.inference4j.model.HuggingFaceModelSource;
import io.github.inference4j.model.ResolvedModel;
import io.quarkus.test.QuarkusUnitTest;

class Inference4jDashboardReadOnlyTest {

    private static final String REPO = "inference4j/bge-reranker-v2-m3";
    private static final Path CACHE_DIR = StubModelCacheHelper.createTempCache("q-inf4j-dash-ro-");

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
                    .addAsResource("reranker-stub.onnx"))
            .overrideConfigKey("quarkus.inference4j.cache-dir", CACHE_DIR.toString())
            .overrideConfigKey("quarkus.inference4j.offline", "true")
            .overrideConfigKey("quarkus.inference4j.dashboard.enabled", "true");

    @Test
    void servesStaticAssetsAndReadEndpoints() {
        given().redirects().follow(false)
                .when().get("/q/inference4j")
                .then()
                .statusCode(307)
                .header("Location", equalTo("inference4j/"));

        given().redirects().follow(false)
                .when().get("/q/inference4j/")
                .then()
                .statusCode(200)
                .contentType(containsString("text/html"))
                .header("Cache-Control", containsString("no-cache"))
                .body(containsString("inference4j"));

        when().get("/q/inference4j/dashboard.js")
                .then()
                .statusCode(200)
                .contentType(containsString("application/javascript"));

        when().get("/q/inference4j/vendor/alpine-3.17.5.min.js")
                .then()
                .statusCode(200);

        when().get("/q/inference4j/not-found.txt")
                .then()
                .statusCode(404);

        when().get("/q/inference4j/api/inference4j")
                .then()
                .statusCode(404);

        when().get("/q/inference4j/api/inference4j/")
                .then()
                .statusCode(404);

        when().get("/q/inference4j/foo/inference4j/dashboard.js")
                .then()
                .statusCode(404);

        when().post("/q/inference4j/api/info")
                .then()
                .statusCode(405);

        given().queryParam("repo", REPO)
                .queryParam("check", "true")
                .when().get("/q/inference4j/api/cache/model")
                .then()
                .statusCode(409);

        when().get("/q/inference4j/api/info")
                .then()
                .statusCode(200)
                .body("readOnly", equalTo(true));

        when().get("/q/inference4j/api/cache")
                .then()
                .statusCode(200)
                .body("models", equalTo(1))
                .body("sizeBytes", greaterThan(0));

        when().get("/q/inference4j/api/cache/models")
                .then()
                .statusCode(200)
                .body("$", hasSize(1))
                .body("[0].repoId", equalTo(REPO));

        given().queryParam("repo", REPO)
                .when().get("/q/inference4j/api/cache/model")
                .then()
                .statusCode(200)
                .body("repoId", equalTo(REPO));

        when().get("/q/inference4j/api/cache/model")
                .then()
                .statusCode(400);

        given().queryParam("repo", "inference4j/missing")
                .when().get("/q/inference4j/api/cache/model")
                .then()
                .statusCode(404);
    }

    @Test
    void rejectsWriteEndpointsWhenReadOnly() {
        given().queryParam("repo", REPO)
                .when().post("/q/inference4j/api/cache/update")
                .then()
                .statusCode(403)
                .body("message", containsString("quarkus.inference4j.dashboard.read-only=false"));

        given().queryParam("repo", REPO)
                .when().delete("/q/inference4j/api/cache/model")
                .then()
                .statusCode(403)
                .body("message", containsString("quarkus.inference4j.dashboard.read-only=false"));

        when().post("/q/inference4j/api/cache/prune")
                .then()
                .statusCode(403)
                .body("message", containsString("quarkus.inference4j.dashboard.read-only=false"));
    }
}
