package com.myares.olympus.ui;

import com.eu.habbo.Emulator;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.myares.olympus.badges.BadgeAdmin;
import com.myares.olympus.websocket.OriginWhitelist;
import com.myares.olympus.websocket.WebSocketServer;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.QueryStringDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * {@code /api/setup/*} and the two config files the UI loads at boot. Reads are open (the files
 * end up in the browser anyway); writes go through {@link SetupAuthorization}.
 */
final class SetupApi {
    private static final Logger LOGGER = LoggerFactory.getLogger(SetupApi.class);
    private static final int PROBE_TIMEOUT_MS = 3000;
    private static final int MAX_PASSWORD_FAILURES = 5;
    private static final long PASSWORD_LOCK_MS = 2 * 60 * 1000L;
    /** Headers a proxy puts the visitor's address in; Cloudflare's own comes first because nothing in front of it can forge it. */
    private static final String[] PROXY_IP_HEADERS = {"CF-Connecting-IP", "X-Real-IP", "X-Forwarded-For"};
    private static final Pattern HEADER_NAME = Pattern.compile("[A-Za-z0-9-]{0,64}");
    static final String INVALID_IP_HEADER = "invalid_ip_header";
    static final String INVALID_PUBLIC_URL = "invalid_public_url";

    private final SetupStore store;
    private final SetupAuthorization authorization;
    private final Consumer<String> onHostConfigured;
    private final SetupSettings emulatorSettings;
    private volatile UiSettings settings;
    private volatile boolean tls;
    private final Map<String, long[]> passwordFailures = new ConcurrentHashMap<>();

    SetupApi(SetupStore store, SetupAuthorization authorization, UiSettings settings, boolean tls, Consumer<String> onHostConfigured,
             SetupSettings emulatorSettings) {
        this.store = store;
        this.authorization = authorization;
        this.settings = settings;
        this.tls = tls;
        this.onHostConfigured = onHostConfigured;
        this.emulatorSettings = emulatorSettings;
    }

    void reload(UiSettings settings) {
        this.settings = settings;
    }

    DiscoveredDefaults discover(FullHttpRequest request) {
        return discover(request, settings.publicUrl);
    }

    private DiscoveredDefaults discover(FullHttpRequest request, String publicUrl) {
        UiSettings current = settings;
        return DiscoveredDefaults.from(RequestOrigin.of(request.headers(), tls, current.port), publicUrl,
                tls, current.wsPort, current.cameraUrl, siteOrigin(request), current.servesAssets());
    }

    /* A cross-origin fetch carries the page origin; same-origin means the client is served from here. */
    private static String siteOrigin(FullHttpRequest request) {
        String origin = request.headers().get(HttpHeaderNames.ORIGIN);
        if (origin == null || origin.equalsIgnoreCase("null") || !(origin.startsWith("http://") || origin.startsWith("https://"))) {
            return "";
        }
        return origin.trim();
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
        if (path.equals("/api/setup/auth") && method.equals(HttpMethod.POST)) {
            return authenticate(request, remote);
        }
        if (path.equals("/api/setup/reset") && method.equals(HttpMethod.POST)) {
            return authorized(request, remote) ? reset() : forbidden();
        }
        if (path.equals("/api/setup/probe") && method.equals(HttpMethod.GET)) {
            return authorized(request, remote) ? probe(request) : forbidden();
        }
        if (path.equals("/api/setup/assets-folder") && method.equals(HttpMethod.GET)) {
            return authorized(request, remote) ? folderCheck(request, AssetsFolder.problem(dirParameter(request))) : forbidden();
        }
        if (path.equals("/api/setup/site-folder") && method.equals(HttpMethod.GET)) {
            return authorized(request, remote) ? folderCheck(request, SiteFolder.problem(dirParameter(request))) : forbidden();
        }
        return HttpResponses.error(HttpResponseStatus.NOT_FOUND, "not_found");
    }

    private boolean authorized(FullHttpRequest request, SocketAddress remote) {
        return authorization.allows(remote, request.headers().get(SetupAuthorization.TOKEN_HEADER));
    }

    private static FullHttpResponse forbidden() {
        return HttpResponses.error(HttpResponseStatus.FORBIDDEN, "setup_token_required");
    }

    /*
     * The game socket only answers pages on a whitelisted host. The page that unlocked the setup gets in
     * right away, so the connection test of the wizard runs against the whitelist the hotel will have.
     */
    private void allowPageHost(FullHttpRequest request) {
        String origin = siteOrigin(request);
        String host = origin.isEmpty() ? RequestOrigin.of(request.headers(), tls, settings.port).host : OriginWhitelist.hostOf(origin);
        if (host != null) {
            onHostConfigured.accept(host);
        }
    }

    private FullHttpResponse state(FullHttpRequest request, SocketAddress remote) {
        UiSettings current = settings;
        if (authorized(request, remote)) {
            allowPageHost(request);
        }
        JsonObject body = new JsonObject();
        body.addProperty("completed", store.isCompleted());
        body.addProperty("writable", store.isWritable());
        body.addProperty("loopback", SetupAuthorization.isLoopback(remote));
        body.add("discovered", discover(request).toJson());
        body.add("auth", authState(request, remote));

        JsonObject emulator = new JsonObject();
        emulator.addProperty("version", Emulator.version);
        emulator.addProperty("ws.port", current.wsPort);
        emulator.addProperty("tls", tls);
        body.add("emulator", emulator);

        JsonObject assets = new JsonObject();
        assets.addProperty("present", current.assetsPresent());
        assets.addProperty("dir", current.servesAssets() ? current.assetsDir.getAbsolutePath() : null);
        String badgeDir = emulatorSettings.value(AssetsFolder.BADGES_KEY);
        assets.addProperty("folder", current.servesAssets() ? current.assetsDir.getAbsolutePath() : AssetsFolder.of(badgeDir));
        assets.addProperty("badges.usable", BadgeAdmin.isUsableDirectory(badgeDir));
        body.add("assets", assets);

        /* A stock database carries the folders of the server it was exported from: not proposed unless it is here too. */
        String cameraDir = emulatorSettings.value(UiSettings.CAMERA_DIR_KEY);
        String siteDir = SiteFolder.of(cameraDir);
        JsonObject site = new JsonObject();
        site.addProperty("folder", siteDir != null && new File(siteDir).isDirectory() ? siteDir : null);
        site.addProperty("usable", BadgeAdmin.isUsableDirectory(cameraDir));
        body.add("site", site);

        JsonArray seen = new JsonArray();
        for (String header : PROXY_IP_HEADERS) {
            if (request.headers().contains(header)) {
                seen.add(header);
            }
        }
        JsonObject proxy = new JsonObject();
        proxy.addProperty("ip.header", emulatorSettings.value(WebSocketServer.IP_HEADER_KEY).trim());
        proxy.add("ip.headers.seen", seen);
        proxy.addProperty("public.url", current.publicUrl);
        body.add("proxy", proxy);

        JsonObject ui = new JsonObject();
        ui.addProperty("dir", current.servesClient() ? current.uiDir.getAbsolutePath() : null);
        ui.addProperty("configuration.dir", store.directory().getAbsolutePath());
        body.add("ui", ui);

        return HttpResponses.json(HttpResponseStatus.OK, body);
    }

    /** Who the {@code sso} ticket in the client URL belongs to, so the page can ask that person's password; whether a presented token unlocks. */
    private JsonObject authState(FullHttpRequest request, SocketAddress remote) {
        JsonObject auth = new JsonObject();
        auth.addProperty("required", true);
        auth.addProperty("min.rank", settings.setupMinRank);
        String presented = request.headers().get(SetupAuthorization.TOKEN_HEADER);
        if (presented != null) {
            auth.addProperty("token.accepted", authorization.allows(remote, presented));
        }

        List<String> tickets = new QueryStringDecoder(request.uri()).parameters().get("sso");
        String ticket = tickets == null || tickets.isEmpty() ? null : tickets.get(0);
        SetupAccounts.Account account = null;
        try {
            account = SetupAccounts.findBySsoTicket(ticket);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> cannot look up the sso ticket", e);
        }
        if (account == null) {
            auth.add("account", null);
            return auth;
        }
        JsonObject who = new JsonObject();
        who.addProperty("username", account.username);
        who.addProperty("rank", account.rank);
        who.addProperty("allowed", account.rank >= settings.setupMinRank);
        auth.add("account", who);
        return auth;
    }

    /** {@code {sso, password}} -> a session token for {@link SetupAuthorization#TOKEN_HEADER}. */
    private FullHttpResponse authenticate(FullHttpRequest request, SocketAddress remote) {
        String ip = remote instanceof InetSocketAddress ? ((InetSocketAddress) remote).getAddress().getHostAddress() : "unknown";
        long now = System.currentTimeMillis();
        long[] failures = passwordFailures.get(ip);
        if (failures != null && failures[1] > now) {
            return HttpResponses.error(HttpResponseStatus.TOO_MANY_REQUESTS, "too_many_attempts");
        }

        JsonObject body = parseBody(request);
        if (body == null) {
            return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, "invalid_json");
        }
        String ticket = stringOrEmpty(body, "sso");
        String password = stringOrEmpty(body, "password");

        SetupAccounts.Account account;
        try {
            account = SetupAccounts.findBySsoTicket(ticket);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> cannot look up the sso ticket", e);
            return HttpResponses.error(HttpResponseStatus.INTERNAL_SERVER_ERROR, "database_error");
        }
        if (account == null) {
            return HttpResponses.error(HttpResponseStatus.UNAUTHORIZED, "unknown_ticket");
        }
        if (account.rank < settings.setupMinRank) {
            return HttpResponses.error(HttpResponseStatus.FORBIDDEN, "rank_too_low");
        }
        if (!PasswordHash.isSupported(account.passwordHash)) {
            LOGGER.warn("Olympus UI -> password of {} is not a bcrypt hash, the setup cannot verify it", account.username);
            return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, "password_hash_unsupported");
        }
        if (!PasswordHash.matches(account.passwordHash, password)) {
            recordPasswordFailure(ip, now);
            return HttpResponses.error(HttpResponseStatus.UNAUTHORIZED, "invalid_password");
        }

        passwordFailures.remove(ip);
        LOGGER.info("Olympus UI -> setup unlocked by {} (rank {}) from {}", account.username, account.rank, ip);
        allowPageHost(request);
        JsonObject response = new JsonObject();
        response.addProperty("ok", true);
        response.addProperty("token", authorization.issueSession(now));
        response.addProperty("username", account.username);
        return HttpResponses.json(HttpResponseStatus.OK, response);
    }

    private void recordPasswordFailure(String ip, long now) {
        long[] failures = passwordFailures.computeIfAbsent(ip, key -> new long[2]);
        failures[0]++;
        if (failures[0] >= MAX_PASSWORD_FAILURES) {
            failures[0] = 0;
            failures[1] = now + PASSWORD_LOCK_MS;
        }
    }

    private static String stringOrEmpty(JsonObject body, String key) {
        JsonElement value = body.get(key);
        return value == null || !value.isJsonPrimitive() ? "" : value.getAsString();
    }

    private FullHttpResponse save(FullHttpRequest request) {
        JsonObject body = parseBody(request);
        if (body == null) {
            return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, "invalid_json");
        }

        /* Every answer is checked before anything is stored: a refused one leaves the hotel as it was. */
        Map<String, String> changes = new LinkedHashMap<>();
        String publicUrl = settings.publicUrl;

        JsonObject proxy = objectOrNull(body, "proxy");
        if (proxy != null && proxy.has("ip.header")) {
            String header = stringOrEmpty(proxy, "ip.header").trim();
            if (!HEADER_NAME.matcher(header).matches()) {
                return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, INVALID_IP_HEADER);
            }
            changes.put(WebSocketServer.IP_HEADER_KEY, header);
        }
        if (proxy != null && proxy.has("public.url")) {
            publicUrl = stringOrEmpty(proxy, "public.url").trim().replaceAll("/+$", "");
            if (!publicUrl.isEmpty() && !publicUrl.startsWith("http://") && !publicUrl.startsWith("https://")) {
                return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, INVALID_PUBLIC_URL);
            }
            changes.put(UiSettings.PUBLIC_URL_KEY, publicUrl);
        }

        JsonObject assets = objectOrNull(body, "assets");
        String assetsDir = assets == null ? "" : stringOrEmpty(assets, "dir").trim();
        if (!assetsDir.isEmpty()) {
            String problem = AssetsFolder.problem(assetsDir);
            if (problem != null) {
                return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, problem);
            }
            changes.put(AssetsFolder.BADGES_KEY, AssetsFolder.badges(assetsDir));
        }

        JsonObject site = objectOrNull(body, "site");
        String siteDir = site == null ? "" : stringOrEmpty(site, "dir").trim();
        if (!siteDir.isEmpty()) {
            String problem = SiteFolder.problem(siteDir);
            if (problem != null) {
                return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, problem);
            }
            try {
                SiteFolder.prepare(siteDir);
            } catch (IOException e) {
                LOGGER.error("Olympus UI -> could not create the user content folders below {}", siteDir, e);
                return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, SiteFolder.UNWRITABLE);
            }
            DiscoveredDefaults target = discover(request, publicUrl);
            changes.putAll(SiteFolder.settings(siteDir, target.siteCameraUrl(), target.voiceUrl()));
        }

        JsonObject rendererTemplate;
        JsonObject uiTemplate;
        try {
            rendererTemplate = ConfigTemplates.load(ConfigTemplates.RENDERER);
            uiTemplate = ConfigTemplates.load(ConfigTemplates.UI);
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> could not read the UI configuration templates", e);
            return HttpResponses.error(HttpResponseStatus.INTERNAL_SERVER_ERROR, "write_failed");
        }

        Map<String, String> previous = new LinkedHashMap<>();
        for (String key : changes.keySet()) {
            previous.put(key, emulatorSettings.value(key));
        }

        if (!changes.isEmpty()) {
            try {
                emulatorSettings.store(changes);
            } catch (SQLException e) {
                LOGGER.error("Olympus UI -> could not store {}", changes.keySet(), e);
                return HttpResponses.error(HttpResponseStatus.INTERNAL_SERVER_ERROR, "database_error");
            }
        }

        /*
         * The files are worked out from the settings just stored, so they come second. A failed write puts
         * the settings back: the hotel is as it was and the setup stays open.
         */
        try {
            DiscoveredDefaults discovered = discover(request);
            JsonObject renderer = ConfigTemplates.apply(ConfigTemplates.apply(rendererTemplate, discovered.rendererValues()), objectOrNull(body, "renderer"));
            JsonObject ui = ConfigTemplates.apply(ConfigTemplates.apply(uiTemplate, discovered.uiValues()), objectOrNull(body, "ui"));
            store.save(renderer, ui, discovered);
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> could not write the UI configuration into {}", store.directory(), e);
            if (!previous.isEmpty()) {
                try {
                    emulatorSettings.store(previous);
                } catch (SQLException restoreError) {
                    LOGGER.error("Olympus UI -> could not put back {}", previous.keySet(), restoreError);
                }
            }
            return HttpResponses.error(HttpResponseStatus.INTERNAL_SERVER_ERROR, "write_failed");
        }

        allowPageHost(request);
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

    private static String dirParameter(FullHttpRequest request) {
        List<String> dirs = new QueryStringDecoder(request.uri()).parameters().get("dir");
        return dirs == null || dirs.isEmpty() ? "" : dirs.get(0).trim();
    }

    private static FullHttpResponse folderCheck(FullHttpRequest request, String problem) {
        JsonObject body = new JsonObject();
        body.addProperty("dir", dirParameter(request));
        body.addProperty("ok", problem == null);
        if (problem != null) {
            body.addProperty("error", problem);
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
