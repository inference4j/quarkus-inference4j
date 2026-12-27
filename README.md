# Quarkus Inference4j

Quarkus extension for [inference4j](https://github.com/inference4j/inference4j) — run local ONNX ML models (NLP and audio) directly inside Quarkus applications with lazy CDI beans, optional warmup, and clean shutdown.

## Coordinates

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>io.quarkiverse.inference4j</groupId>
            <artifactId>quarkus-inference4j-bom</artifactId>
            <version>1.0.0-SNAPSHOT</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>io.quarkiverse.inference4j</groupId>
        <artifactId>quarkus-inference4j</artifactId>
    </dependency>
</dependencies>
```

The BOM pins `com.microsoft.onnxruntime:onnxruntime:1.32.0` alongside `inference4j`.

## Configuration

Every task is opt-in and lazy by default (models load on first use unless `warmup=true`):

```properties
quarkus.inference4j.cache-dir=/var/cache/inference4j
quarkus.inference4j.offline=false
quarkus.inference4j.warmup=false

# NLP
quarkus.inference4j.nlp.text-classifier.enabled=true
quarkus.inference4j.nlp.text-embedder.enabled=true
quarkus.inference4j.nlp.text-embedder.model-id=inference4j/all-MiniLM-L6-v2
quarkus.inference4j.nlp.search-reranker.enabled=true
quarkus.inference4j.nlp.search-reranker.model=minilm
quarkus.inference4j.nlp.named-entity-recognizer.enabled=true
quarkus.inference4j.nlp.prompt-injection-detector.enabled=true
quarkus.inference4j.nlp.zero-shot-entity-recognizer.enabled=true
quarkus.inference4j.nlp.zero-shot-entity-recognizer.preset=pii

# Audio
quarkus.inference4j.audio.speech-recognizer.enabled=true
quarkus.inference4j.audio.vad.enabled=true
quarkus.inference4j.audio.speech-synthesizer.enabled=true
quarkus.inference4j.audio.speech-synthesizer.model=kitten

# Observability & Management UI (optional extensions: quarkus-smallrye-health, quarkus-micrometer, quarkus-vertx-http)
quarkus.inference4j.health.enabled=true
quarkus.inference4j.health.model-cache-ttl=10s
quarkus.inference4j.metrics.enabled=true
quarkus.inference4j.dashboard.enabled=false
quarkus.inference4j.dashboard.path=inference4j
quarkus.inference4j.dashboard.read-only=true
```

## Building

Targets Quarkus 3.40 LTS and Java 17+.

```bash
# Publish inference4j snapshot locally while building against post-0.15.0 main:
../inference4j/gradlew -p ../inference4j publishToMavenLocal -Pversion=0.15.1-SNAPSHOT

# Build, verify formatting, and run tests:
mvn verify -Dno-format
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
