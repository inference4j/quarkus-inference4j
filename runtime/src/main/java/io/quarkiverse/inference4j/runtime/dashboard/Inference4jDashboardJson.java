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
package io.quarkiverse.inference4j.runtime.dashboard;

import java.util.List;
import java.util.Locale;

import io.github.inference4j.dashboard.CacheSummary;
import io.github.inference4j.dashboard.DiskUsage;
import io.github.inference4j.dashboard.ModelCheck;
import io.github.inference4j.dashboard.ModelView;
import io.github.inference4j.dashboard.UpdateStatus;
import io.github.inference4j.model.CachedFile;
import io.github.inference4j.model.CachedSnapshot;
import io.github.inference4j.model.EvictionResult;
import io.github.inference4j.model.ModelRevision;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

/**
 * Reflection-free JSON serialization for the model cache dashboard API using Vert.x JSON types.
 */
final class Inference4jDashboardJson {

    private Inference4jDashboardJson() {
    }

    static JsonObject cacheSummary(CacheSummary summary) {
        JsonObject json = new JsonObject()
                .put("models", summary.models())
                .put("snapshots", summary.snapshots())
                .put("snapshotsInUse", summary.snapshotsInUse())
                .put("updatesAvailable", summary.updatesAvailable())
                .put("stale", summary.stale())
                .put("updating", summary.updating())
                .put("sizeBytes", summary.sizeBytes())
                .put("supersededBytes", summary.supersededBytes());
        DiskUsage disk = summary.disk();
        if (disk != null) {
            json.put("disk", new JsonObject()
                    .put("totalBytes", disk.totalBytes())
                    .put("usableBytes", disk.usableBytes()));
        } else {
            json.putNull("disk");
        }
        return json;
    }

    static JsonArray models(List<ModelView> views) {
        JsonArray array = new JsonArray();
        for (ModelView view : views) {
            array.add(modelView(view));
        }
        return array;
    }

    static JsonObject modelView(ModelView view) {
        JsonArray snapshots = new JsonArray();
        for (CachedSnapshot snapshot : view.snapshots()) {
            snapshots.add(cachedSnapshot(snapshot));
        }
        JsonObject json = new JsonObject()
                .put("repoId", view.repoId())
                .put("revision", view.revision())
                .put("lastChecked", view.lastChecked() != null ? view.lastChecked().toString() : null)
                .put("remoteRevision", view.remoteRevision())
                .put("updateAvailable", view.updateAvailable())
                .put("stale", view.stale())
                .put("updating", view.updating())
                .put("snapshots", snapshots)
                .put("sizeBytes", view.sizeBytes());
        ModelCheck check = view.check();
        if (check != null) {
            json.put("check", modelCheck(check));
        } else {
            json.putNull("check");
        }
        return json;
    }

    static JsonObject evictionResult(EvictionResult result) {
        JsonArray removed = new JsonArray();
        for (ModelRevision revision : result.removed()) {
            removed.add(modelRevision(revision));
        }
        JsonArray inUse = new JsonArray();
        for (ModelRevision revision : result.inUse()) {
            inUse.add(modelRevision(revision));
        }
        return new JsonObject()
                .put("removed", removed)
                .put("inUse", inUse)
                .put("freedBytes", result.freedBytes());
    }

    static JsonObject updateStatus(String repoId, UpdateStatus status) {
        return new JsonObject()
                .put("repoId", repoId)
                .put("status", status.name().toLowerCase(Locale.ROOT).replace('_', '-'));
    }

    static JsonObject error(int status, String message) {
        return new JsonObject()
                .put("status", status)
                .put("message", message);
    }

    private static JsonObject cachedSnapshot(CachedSnapshot snapshot) {
        JsonArray files = new JsonArray();
        for (CachedFile file : snapshot.files()) {
            files.add(new JsonObject()
                    .put("path", file.path())
                    .put("id", file.id())
                    .put("sizeBytes", file.sizeBytes()));
        }
        return new JsonObject()
                .put("revision", snapshot.revision())
                .put("current", snapshot.current())
                .put("leases", snapshot.leases())
                .put("files", files)
                .put("sizeBytes", snapshot.sizeBytes());
    }

    private static JsonObject modelCheck(ModelCheck check) {
        return new JsonObject()
                .put("cachedRevision", check.cachedRevision())
                .put("remoteRevision", check.remoteRevision())
                .put("changedFiles", new JsonArray(check.changedFiles()))
                .put("checkedAt", check.checkedAt() != null ? check.checkedAt().toString() : null)
                .put("updateAvailable", check.updateAvailable());
    }

    private static JsonObject modelRevision(ModelRevision revision) {
        return new JsonObject()
                .put("repoId", revision.repoId())
                .put("commit", revision.commit());
    }
}
