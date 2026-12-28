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

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import io.github.inference4j.dashboard.CacheError;
import io.github.inference4j.dashboard.ModelCacheService;
import io.github.inference4j.dashboard.UpdateStatus;
import io.quarkus.arc.Arc;
import io.vertx.core.Handler;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.ext.web.RoutingContext;

/**
 * Vert.x handler serving {@code inference4j-core}'s static model cache dashboard and JSON API.
 */
public final class Inference4jDashboardHandler implements Handler<RoutingContext> {

    private static final String STATIC_PREFIX = "io/github/inference4j/dashboard/static/";
    private static final String JSON_CONTENT_TYPE = "application/json; charset=utf-8";

    private static final Map<String, String> STATIC_ASSETS = Map.of(
            "index.html", "text/html; charset=utf-8",
            "dashboard.css", "text/css; charset=utf-8",
            "dashboard.js", "application/javascript; charset=utf-8",
            "vendor/alpine-3.17.5.min.js", "application/javascript; charset=utf-8",
            "vendor/chartist-1.5.0.css", "text/css; charset=utf-8",
            "vendor/chartist-1.5.0.min.js", "application/javascript; charset=utf-8",
            "vendor/THIRD-PARTY-LICENSES.txt", "text/plain; charset=utf-8");

    private final String subPathSegment;
    private final String redirectTarget;
    private final boolean readOnly;
    private final boolean rootRoute;

    public Inference4jDashboardHandler(String subPath, boolean readOnly) {
        this(subPath, readOnly, false);
    }

    public Inference4jDashboardHandler(String subPath, boolean readOnly, boolean rootRoute) {
        this.subPathSegment = "/" + stripSlashes(subPath);
        this.redirectTarget = this.subPathSegment.substring(this.subPathSegment.lastIndexOf('/') + 1) + "/";
        this.readOnly = readOnly;
        this.rootRoute = rootRoute;
    }

    @Override
    public void handle(RoutingContext ctx) {
        String path = ctx.normalizedPath();
        HttpMethod method = ctx.request().method();

        if (rootRoute) {
            if (path.endsWith("/")) {
                if (method == HttpMethod.GET) {
                    serveStatic(ctx, "index.html");
                } else {
                    sendError(ctx, 405, "Method not allowed");
                }
            } else if (method == HttpMethod.GET) {
                ctx.response()
                        .setStatusCode(307)
                        .putHeader(HttpHeaders.LOCATION, redirectTarget)
                        .end();
            } else {
                sendError(ctx, 405, "Method not allowed");
            }
            return;
        }

        String prefix = resolveWildcardPrefix(ctx, subPathSegment);
        if (prefix == null || !path.startsWith(prefix)) {
            sendError(ctx, 404, "Not found");
            return;
        }

        String relative = path.substring(prefix.length());
        if (relative.isEmpty()) {
            if (method == HttpMethod.GET) {
                serveStatic(ctx, "index.html");
            } else {
                sendError(ctx, 405, "Method not allowed");
            }
            return;
        }

        if (relative.startsWith("api/")) {
            handleApi(ctx, method, relative.substring("api/".length()));
            return;
        }

        if (method == HttpMethod.GET) {
            serveStatic(ctx, relative);
        } else {
            sendError(ctx, 405, "Method not allowed");
        }
    }

    private void handleApi(RoutingContext ctx, HttpMethod method, String endpoint) {
        ModelCacheService service = Arc.container().instance(ModelCacheService.class).get();
        if (service == null) {
            sendError(ctx, 503, "ModelCacheService is not available");
            return;
        }
        switch (endpoint) {
            case "info" -> {
                if (method != HttpMethod.GET) {
                    sendError(ctx, 405, "Method not allowed");
                    return;
                }
                sendJson(ctx, 200, "{\"readOnly\":" + readOnly + "}");
            }
            case "cache" -> {
                if (method != HttpMethod.GET) {
                    sendError(ctx, 405, "Method not allowed");
                    return;
                }
                execute(ctx, service, () -> sendJson(ctx, 200,
                        Inference4jDashboardJson.cacheSummary(service.summary()).encode()));
            }
            case "cache/models" -> {
                if (method != HttpMethod.GET) {
                    sendError(ctx, 405, "Method not allowed");
                    return;
                }
                execute(ctx, service, () -> sendJson(ctx, 200,
                        Inference4jDashboardJson.models(service.models()).encode()));
            }
            case "cache/model" -> {
                if (method == HttpMethod.GET) {
                    handleGetModel(ctx, service);
                } else if (method == HttpMethod.DELETE) {
                    handleDeleteModel(ctx, service);
                } else {
                    sendError(ctx, 405, "Method not allowed");
                }
            }
            case "cache/update" -> {
                if (method != HttpMethod.POST) {
                    sendError(ctx, 405, "Method not allowed");
                    return;
                }
                handleUpdateModel(ctx, service);
            }
            case "cache/prune" -> {
                if (method != HttpMethod.POST) {
                    sendError(ctx, 405, "Method not allowed");
                    return;
                }
                executeWrite(ctx, service, () -> sendJson(ctx, 200,
                        Inference4jDashboardJson.evictionResult(service.prune()).encode()));
            }
            default -> sendError(ctx, 404, "Not found");
        }
    }

    private void handleGetModel(RoutingContext ctx, ModelCacheService service) {
        execute(ctx, service, () -> {
            String repo = requireRepo(ctx);
            boolean check = Boolean.parseBoolean(ctx.queryParams().get("check"));
            var found = check ? service.check(repo) : service.model(repo);
            if (found.isEmpty()) {
                sendNotCached(ctx, repo);
                return;
            }
            sendJson(ctx, 200, Inference4jDashboardJson.modelView(found.get()).encode());
        });
    }

    private void handleUpdateModel(RoutingContext ctx, ModelCacheService service) {
        executeWrite(ctx, service, () -> {
            String repo = requireRepo(ctx);
            Optional<UpdateStatus> status = service.startUpdate(repo);
            if (status.isEmpty()) {
                sendNotCached(ctx, repo);
                return;
            }
            sendJson(ctx, 202, Inference4jDashboardJson.updateStatus(repo, status.get()).encode());
        });
    }

    private void handleDeleteModel(RoutingContext ctx, ModelCacheService service) {
        executeWrite(ctx, service, () -> {
            String repo = requireRepo(ctx);
            String revision = ctx.queryParams().get("revision");
            if (revision == null) {
                var evicted = service.evict(repo);
                if (evicted.isEmpty()) {
                    sendNotCached(ctx, repo);
                    return;
                }
                sendJson(ctx, 200, Inference4jDashboardJson.evictionResult(evicted.get()).encode());
                return;
            }
            if (revision.isBlank()) {
                throw new IllegalArgumentException("The 'revision' parameter must not be blank");
            }
            if (service.model(repo).isEmpty()) {
                sendNotCached(ctx, repo);
                return;
            }
            var evicted = service.evict(repo, revision);
            if (evicted.isEmpty()) {
                sendError(ctx, 404, repo + " has no cached snapshot at revision " + revision);
                return;
            }
            sendJson(ctx, 200, Inference4jDashboardJson.evictionResult(evicted.get()).encode());
        });
    }

    private void executeWrite(RoutingContext ctx, ModelCacheService service, Runnable action) {
        if (readOnly) {
            sendError(ctx, 403,
                    "The dashboard is read-only: set quarkus.inference4j.dashboard.read-only=false to allow changes");
            return;
        }
        execute(ctx, service, action);
    }

    private void execute(RoutingContext ctx, ModelCacheService service, Runnable action) {
        try {
            action.run();
        } catch (MissingParameterException ex) {
            sendError(ctx, 400, ex.getMessage());
        } catch (RuntimeException ex) {
            CacheError error = service.error(ex);
            sendError(ctx, error.status(), error.message());
        }
    }

    private static void serveStatic(RoutingContext ctx, String relativePath) {
        String contentType = STATIC_ASSETS.get(relativePath);
        if (contentType == null) {
            sendError(ctx, 404, "Not found");
            return;
        }
        byte[] bytes = loadAsset(STATIC_PREFIX + relativePath,
                () -> Inference4jDashboardHandler.class.getClassLoader().getResourceAsStream(STATIC_PREFIX + relativePath));
        if (bytes == null) {
            sendError(ctx, 404, "Not found");
            return;
        }
        HttpServerResponse response = ctx.response();
        response.setStatusCode(200)
                .putHeader(HttpHeaders.CONTENT_TYPE, contentType)
                .putHeader(HttpHeaders.CACHE_CONTROL, "no-cache")
                .end(Buffer.buffer(bytes));
    }

    private static byte[] loadAsset(String resourcePath, Supplier<InputStream> fallback) {
        ClassLoader tccl = Thread.currentThread().getContextClassLoader();
        if (tccl != null) {
            try (InputStream in = tccl.getResourceAsStream(resourcePath)) {
                if (in != null) {
                    return in.readAllBytes();
                }
            } catch (IOException ex) {
                return null;
            }
        }
        try (InputStream in = fallback.get()) {
            return in != null ? in.readAllBytes() : null;
        } catch (IOException ex) {
            return null;
        }
    }

    private static String resolveWildcardPrefix(RoutingContext ctx, String subPathSegment) {
        String segmentPrefix = subPathSegment + "/";
        String normalizedPath = ctx.normalizedPath();
        String mount = ctx.mountPoint();
        String routePath = ctx.currentRoute() != null ? ctx.currentRoute().getPath() : null;
        if (routePath != null && !routePath.isEmpty()) {
            String cleanRoute = routePath.endsWith("*") ? routePath.substring(0, routePath.length() - 1) : routePath;
            if (!cleanRoute.endsWith("/")) {
                cleanRoute = cleanRoute + "/";
            }
            String cleanMount = mount;
            while (cleanMount != null && cleanMount.endsWith("/")) {
                cleanMount = cleanMount.substring(0, cleanMount.length() - 1);
            }
            String full = (cleanMount != null && !cleanMount.isEmpty() && !cleanRoute.startsWith(cleanMount))
                    ? cleanMount + cleanRoute
                    : cleanRoute;
            if (full.endsWith(segmentPrefix) && normalizedPath.startsWith(full)) {
                return full;
            }
        }
        int idx = normalizedPath.indexOf(segmentPrefix);
        return idx >= 0 ? normalizedPath.substring(0, idx + segmentPrefix.length()) : null;
    }

    private static String requireRepo(RoutingContext ctx) {
        String repo = ctx.queryParams().get("repo");
        if (repo == null || repo.isBlank()) {
            throw new MissingParameterException("The 'repo' parameter is required");
        }
        return repo;
    }

    private static void sendNotCached(RoutingContext ctx, String repo) {
        sendError(ctx, 404, repo + " is not cached");
    }

    private static void sendError(RoutingContext ctx, int status, String message) {
        sendJson(ctx, status, Inference4jDashboardJson.error(status, message).encode());
    }

    private static void sendJson(RoutingContext ctx, int status, String json) {
        ctx.response()
                .setStatusCode(status)
                .putHeader(HttpHeaders.CONTENT_TYPE, JSON_CONTENT_TYPE)
                .putHeader(HttpHeaders.CACHE_CONTROL, "no-store")
                .end(json);
    }

    private static String stripSlashes(String path) {
        String result = path == null ? "" : path.trim();
        while (result.startsWith("/")) {
            result = result.substring(1);
        }
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private static final class MissingParameterException extends RuntimeException {

        MissingParameterException(String message) {
            super(message);
        }
    }
}
