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
package io.quarkiverse.inference4j.runtime.health;

import java.time.Duration;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.spi.Bean;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.inject.Inject;

import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;
import org.eclipse.microprofile.health.Readiness;
import org.jboss.logging.Logger;

import io.github.inference4j.InferenceTask;
import io.github.inference4j.generation.GenerativeTask;
import io.github.inference4j.model.CachedModel;
import io.github.inference4j.model.ModelCache;
import io.github.inference4j.nlp.PromptInjectionDetector;
import io.github.inference4j.nlp.ZeroShotEntityRecognizer;
import io.quarkiverse.inference4j.runtime.config.Inference4jRuntimeConfig;

/**
 * SmallRye Health readiness check reporting configured task count (without initializing lazy task beans)
 * and TTL-cached local model cache staleness/update metadata.
 */
@Readiness
@ApplicationScoped
public class Inference4jReadinessCheck implements HealthCheck {

    private static final Logger LOG = Logger.getLogger(Inference4jReadinessCheck.class);

    private final BeanManager beanManager;
    private final Instance<ModelCache> modelCaches;
    private final CachedListing listing;

    @Inject
    public Inference4jReadinessCheck(
            BeanManager beanManager,
            Instance<ModelCache> modelCaches,
            Inference4jRuntimeConfig runtimeConfig) {
        this.beanManager = beanManager;
        this.modelCaches = modelCaches;
        this.listing = new CachedListing(runtimeConfig.health().modelCacheTtl());
    }

    @Override
    public HealthCheckResponse call() {
        int taskCount = countConfiguredTasks();
        HealthCheckResponseBuilder response = HealthCheckResponse.named("inference4j")
                .up()
                .withData("tasks", taskCount);
        if (taskCount == 0) {
            response.withData("reason", "No inference4j tasks configured");
        }
        if (modelCaches.isResolvable()) {
            addCacheDetails(response, listing.get(modelCaches.get()));
        }
        return response.build();
    }

    private int countConfiguredTasks() {
        Set<Bean<?>> beans = Collections.newSetFromMap(new IdentityHashMap<>());
        beans.addAll(beanManager.getBeans(InferenceTask.class));
        beans.addAll(beanManager.getBeans(GenerativeTask.class));
        beans.addAll(beanManager.getBeans(PromptInjectionDetector.class));
        beans.addAll(beanManager.getBeans(ZeroShotEntityRecognizer.class));
        return beans.size();
    }

    private static void addCacheDetails(HealthCheckResponseBuilder response, List<CachedModel> models) {
        if (models == null) {
            return;
        }
        List<String> staleIds = models.stream()
                .filter(CachedModel::stale)
                .map(CachedModel::repoId)
                .toList();
        List<String> updateIds = models.stream()
                .filter(CachedModel::updateAvailable)
                .map(CachedModel::repoId)
                .toList();
        response.withData("cachedModels", models.size())
                .withData("staleModels", staleIds.size())
                .withData("updatesAvailable", updateIds.size());
        if (!staleIds.isEmpty()) {
            response.withData("staleModelIds", String.join(",", staleIds));
        }
        if (!updateIds.isEmpty()) {
            response.withData("updatesAvailableIds", String.join(",", updateIds));
        }
    }

    private static final class CachedListing {

        private record Snapshot(ModelCache cache, long takenAtNanos, List<CachedModel> models) {
        }

        private final AtomicReference<Snapshot> last = new AtomicReference<>();
        private final long ttlNanos;

        CachedListing(Duration ttl) {
            this.ttlNanos = ttl.toNanos();
        }

        List<CachedModel> get(ModelCache cache) {
            long now = System.nanoTime();
            Snapshot snapshot = last.get();
            if (snapshot != null && snapshot.cache() == cache && now - snapshot.takenAtNanos() < ttlNanos) {
                return snapshot.models();
            }
            try {
                List<CachedModel> models = cache.list();
                last.set(new Snapshot(cache, now, models));
                return models;
            } catch (RuntimeException ex) {
                LOG.debugf("Cannot list the model cache: %s", ex.toString());
                return null;
            }
        }
    }
}
