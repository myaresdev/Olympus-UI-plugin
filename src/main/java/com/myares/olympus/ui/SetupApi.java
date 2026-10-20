package com.myares.olympus.ui;

import com.eu.habbo.Emulator;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.QueryStringDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.SocketAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * {@code /api/setup/*} and the two config files the UI loads at boot. Reads are open (the files
 * end up in the browser anyway); writes go through {@link SetupAuthorization}.
 */
final class SetupApi {
    private static final Logger LOGGER = LoggerFactory.getLogger(SetupApi.class);
    private static final int PROBE_TIMEOUT_MS = 3000;

    private final SetupStore store;
    private final SetupAuthorization authorization;
    private final Consumer<String> onHostConfigured;
    private volatile UiSettings settings;
    private volatile boolean tls;

    SetupApi(SetupStore store, SetupAuthorization authorization, UiSettings settings, boolean tls, Consumer<String> onHostConfigured) {
        this.store = store;
        this.authorization = authorization;
        this.settings = settings;
        this.tls = tls;
        this.onHostConfigured = onHostConfigured;
    }

    void reload(UiSettings settings) {
        this.settings = settings;
    }

    DiscoveredDefaults discover(FullHttpRequest request) {
        UiSettings current = settings;
        return DiscoveredDefaults.from(request.headers().get(HttpHeaderNames.HOST), tls, current.port, current.publicUrl,
                tls, current.wsPort, current.cameraUrl);
    }

    /** Saved file when setup is done, otherwise the template with the discovered values and {@code setup.completed:false}. */
    FullHttpResponse configFile(FullHttpRequest request, String name) {
        try {
            JsonObject saved = store.isCompleted() ? store.read(name) : null;
            if (saved != null) {
                return HttpResponses.json(HttpResponseStatus.OK, saved);
            }
            DiscoveredDefaults discovered = discover(request);
            Map<String, String> values = name.equals(ConfigTemplates.RENDERER) ? discovered.rendererValues() : discovered.uiValues();
            JsonObject proposal = ConfigTemplates.apply(ConfigTemplates.load(name), values);
            return HttpResponses.json(HttpResponseStatus.OK, ConfigTemplates.markCompleted(proposal, false));
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> cannot build {}", name, e);
            return HttpResponses.error(HttpResponseStatus.INTERNAL_SERVER_ERROR, "template_unavailable");
        }
    }

    FullHttpResponse handle(FullHttpRequest request, String path, SocketAddress remote) {
        HttpMethod method = request.method();

        if (path.equals("/api/setup/state") && method.equals(HttpMethod.GET)) {
            return state(request, remote);
        }
        if (path.equals("/api/setup") && method.equals(HttpMethod.POST)) {
            return authorized(request, remote) ? save(request) : forbidden();
        }
        if (path.equals("/api/setup/reset") && method.equals(HttpMethod.POST)) {
            return authorized(request, remote) ? reset() : forbidden();
        }
        if (path.equals("/api/setup/probe") && method.equals(HttpMethod.GET)) {
            return authorized(request, remote) ? probe(request) : forbidden();
        }
        return HttpResponses.error(HttpResponseStatus.NOT_FOUND, "not_found");
    }

    private boolean authorized(FullHttpRequest request, SocketAddress remote) {
        return authorization.allows(remote, request.headers().get(SetupAuthorization.TOKEN_HEADER));
    }

    private static FullHttpResponse forbidden() {
        return HttpResponses.error(HttpResponseStatus.FORBIDDEN, "setup_token_required");
    }

    private FullHttpResponse state(FullHttpRequest request, SocketAddress remote) {
        UiSettings current = settings;
        JsonObject body = new JsonObject();
        body.addProperty("completed", store.isCompleted());
        body.addProperty("writable", store.isWritable());
        body.addProperty("loopback", SetupAuthorization.isLoopback(remote));
        body.add("discovered", discover(request).toJson());

        JsonObject emulator = new JsonObject();
        emulator.addProperty("version", Emulator.version);
        emulator.addProperty("ws.port", current.wsPort);
        emulator.addProperty("tls", tls);
        body.add("emulator", emulator);

        JsonObject assets = new JsonObject();
        assets.addProperty("present", current.assetsPresent());
        assets.addProperty("dir", current.assetsDir.getAbsolutePath());
        body.add("assets", assets);

        JsonObject ui = new JsonObject();
        ui.addProperty("dir", current.uiDir.getAbsolutePath());
        ui.addProperty("configuration.dir", store.directory().getAbsolutePath());
        body.add("ui", ui);

        return HttpResponses.json(HttpResponseStatus.OK, body);
    }

    private FullHttpResponse save(FullHttpRequest request) {
        JsonObject body = parseBody(request);
        if (body == null) {
            return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, "invalid_json");
        }

        try {
            DiscoveredDefaults discovered = discover(request);
            JsonObject renderer = ConfigTemplates.apply(ConfigTemplates.apply(ConfigTemplates.load(ConfigTemplates.RENDERER), discovered.rendererValues()), objectOrNull(body, "renderer"));
            JsonObject ui = ConfigTemplates.apply(ConfigTemplates.apply(ConfigTemplates.load(ConfigTemplates.UI), discovered.uiValues()), objectOrNull(body, "ui"));
            store.save(renderer, ui, discovered);
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> could not write the UI configuration into {}", store.directory(), e);
            return HttpResponses.error(HttpResponseStatus.INTERNAL_SERVER_ERROR, "write_failed");
        }

        String host = DiscoveredDefaults.hostOf(request.headers().get(HttpHeaderNames.HOST), null);
        if (host != null) {
            onHostConfigured.accept(host);
        }
        LOGGER.info("Olympus UI -> setup saved into {}", store.directory());
        return HttpResponses.ok("ok", true);
    }

    private FullHttpResponse reset() {
        try {
            store.reset();
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> could not remove the UI configuration from {}", store.directory(), e);
            return HttpResponses.error(HttpResponseStatus.INTERNAL_SERVER_ERROR, "delete_failed");
        }
        LOGGER.info("Olympus UI -> setup reset, the setup page shows again on next load.");
        return HttpResponses.ok("ok", true);
    }

    /* Done server-side so the browser's CORS rules do not hide a working asset host. */
    private static FullHttpResponse probe(FullHttpRequest request) {
        List<String> urls = new QueryStringDecoder(request.uri()).parameters().get("url");
        String target = urls == null || urls.isEmpty() ? "" : urls.get(0).trim();
        JsonObject body = new JsonObject();
        body.addProperty("url", target);

        if (!target.startsWith("http://") && !target.startsWith("https://")) {
            body.addProperty("ok", false);
            body.addProperty("error", "unsupported_scheme");
            return HttpResponses.json(HttpResponseStatus.OK, body);
        }

        try {
            int status = request(target, "HEAD");
            if (status == HttpURLConnection.HTTP_BAD_METHOD || status == HttpURLConnection.HTTP_NOT_IMPLEMENTED) {
                status = request(target, "GET");
            }
            body.addProperty("ok", status >= 200 && status < 400);
            body.addProperty("status", status);
        } catch (IOException e) {
            body.addProperty("ok", false);
            body.addProperty("error", e.getClass().getSimpleName());
        }
        return HttpResponses.json(HttpResponseStatus.OK, body);
    }

    private static int request(String target, String method) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(target).openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setConnectTimeout(PROBE_TIMEOUT_MS);
            connection.setReadTimeout(PROBE_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(true);
            return connection.getResponseCode();
        } finally {
            connection.disconnect();
        }
    }

    private static JsonObject parseBody(FullHttpRequest request) {
        try {
            String text = request.content().toString(StandardCharsets.UTF_8);
            JsonElement parsed = text.trim().isEmpty() ? new JsonObject() : JsonParser.parseString(text);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (JsonParseException e) {
            return null;
        }
    }

    private static JsonObject objectOrNull(JsonObject body, String key) {
        JsonElement element = body.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }
}
