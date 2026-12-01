package com.myares.olympus.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.DefaultFullHttpRequest;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpVersion;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class UiHttpHandlerTest {
    private static final String TOKEN = "testtoken";

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    private File uiDir;
    private UiHttpHandler handler;
    private UiSettings settings;
    private final Map<String, String> stored = new HashMap<>();
    private final List<String> allowedHosts = new ArrayList<>();
    private boolean databaseDown;
    /* Stands in for emulator_settings: a stored value reaches the running server the way a config reload does. */
    private final SetupSettings emulatorSettings = new SetupSettings() {
        @Override
        public String value(String key) {
            return stored.getOrDefault(key, "");
        }

        @Override
        public void store(Map<String, String> values) throws SQLException {
            if (databaseDown) {
                throw new SQLException("down");
            }
            stored.putAll(values);
            handler.reload(new UiSettings(settings.enabled, settings.host, settings.port, settings.uiDir, settings.assetsDir, settings.configurationDir,
                    stored.getOrDefault(UiSettings.PUBLIC_URL_KEY, settings.publicUrl), settings.wsPort,
                    stored.getOrDefault(UiSettings.CAMERA_URL_KEY, settings.cameraUrl),
                    storedDir(UiSettings.CAMERA_DIR_KEY, settings.cameraDir), storedDir(UiSettings.THUMBNAIL_DIR_KEY, settings.thumbnailDir),
                    storedDir(UiSettings.VOICE_DIR_KEY, settings.voiceDir)));
        }
    };

    private File storedDir(String key, File fallback) {
        return stored.containsKey(key) ? new File(stored.get(key)) : fallback;
    }

    private void apiOnly() {
        settings = new UiSettings(true, "0.0.0.0", 8088, null, null, temp.getRoot(), "", 2096, "", null, null, null);
        handler = new UiHttpHandler(new SetupApi(new SetupStore(temp.getRoot()), new SetupAuthorization(TOKEN), settings, false, host -> { }, emulatorSettings), settings);
    }

    @Before
    public void setUp() throws IOException {
        uiDir = temp.newFolder("ui");
        write(new File(uiDir, "index.html"), "<html>app</html>");
        write(new File(uiDir, "assets/app.js"), "console.log(1)");
        File assets = temp.newFolder("nitro-assets");
        write(new File(assets, "gamedata/FurnitureData.json"), "{}");
        File camera = temp.newFolder("camera");
        write(new File(camera, "1_1.png"), "png");
        write(new File(temp.getRoot(), "secret.txt"), "secret");

        settings = new UiSettings(true, "0.0.0.0", 8088, uiDir, assets, new File(uiDir, "configuration"), "", 2096, "", camera, null, null);
        SetupStore store = new SetupStore(settings.configurationDir);
        SetupApi api = new SetupApi(store, new SetupAuthorization(TOKEN), settings, false, allowedHosts::add, emulatorSettings);
        handler = new UiHttpHandler(api, settings);
    }

    @Test
    public void servesTheSiteWithSpaFallbackAndNoTraversal() {
        assertEquals(200, status(get("/")));
        assertEquals("text/html; charset=utf-8", header(get("/"), HttpHeaderNames.CONTENT_TYPE));
        assertEquals("console.log(1)", body(get("/assets/app.js")));
        assertEquals("public, max-age=3600", header(get("/assets/app.js"), HttpHeaderNames.CACHE_CONTROL));
        assertEquals("<html>app</html>", body(get("/room/12")));
        assertEquals("no-store", header(get("/room/12"), HttpHeaderNames.CACHE_CONTROL));
        assertEquals(404, status(get("/assets/missing.js")));
        assertEquals(404, status(get("/../secret.txt")));
        assertEquals(404, status(get("/assets/%2e%2e/%2e%2e/secret.txt")));
    }

    @Test
    public void servesAssetsAndUserContentFromTheirOwnFolders() {
        assertEquals("{}", body(get("/nitro-assets/gamedata/FurnitureData.json")));
        assertEquals("png", body(get("/usercontent/camera/1_1.png")));
        assertEquals(404, status(get("/usercontent/camera/thumbnail/1.png")));
        assertEquals(404, status(get("/usercontent/voice/a.webm")));
        assertEquals(404, status(get("/nitro-assets/../secret.txt")));
    }

    @Test
    public void proposesTheConfigUntilSetupIsSavedThenServesTheSavedOne() {
        FullHttpResponse proposal = get("/configuration/renderer-config.json");
        JsonObject renderer = JsonParser.parseString(body(proposal)).getAsJsonObject();
        assertEquals("no-store", header(proposal, HttpHeaderNames.CACHE_CONTROL));
        assertFalse(renderer.get(ConfigTemplates.SETUP_COMPLETED).getAsBoolean());
        assertEquals("ws://hotel.test:2096", renderer.get("socket.url").getAsString());
        assertEquals("http://hotel.test:8088/nitro-assets/bundled", renderer.get("asset.url").getAsString());

        JsonObject state = JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject();
        assertFalse(state.get("completed").getAsBoolean());
        assertFalse(state.get("loopback").getAsBoolean());
        assertTrue(state.get("writable").getAsBoolean());
        assertFalse(state.getAsJsonObject("assets").get("present").getAsBoolean());
        assertFalse(state.getAsJsonObject("auth").has("token.accepted"));
        assertFalse(authState("wrong").get("token.accepted").getAsBoolean());
        assertTrue(authState(TOKEN).get("token.accepted").getAsBoolean());

        String payload = "{\"renderer\":{\"socket.url\":\"wss://custom:2096\"},\"ui\":{\"hotel.name\":\"Testhotel\"}}";
        assertEquals(403, status(post("/api/setup", payload, null)));
        assertEquals(403, status(post("/api/setup", payload, "wrong")));
        assertEquals(200, status(post("/api/setup", payload, TOKEN)));
        assertEquals(400, status(post("/api/setup", "{not json", TOKEN)));

        JsonObject saved = JsonParser.parseString(body(get("/configuration/renderer-config.json"))).getAsJsonObject();
        assertTrue(saved.get(ConfigTemplates.SETUP_COMPLETED).getAsBoolean());
        assertEquals("wss://custom:2096", saved.get("socket.url").getAsString());
        assertEquals("http://hotel.test:8088/nitro-assets/bundled", saved.get("asset.url").getAsString());
        JsonObject ui = JsonParser.parseString(body(get("/configuration/ui-config.json"))).getAsJsonObject();
        assertEquals("Testhotel", ui.get("hotel.name").getAsString());
        assertTrue(new File(uiDir, "configuration/" + SetupStore.SETUP_FILE).isFile());

        assertEquals(200, status(post("/api/setup/reset", "", TOKEN)));
        assertFalse(JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().get("completed").getAsBoolean());
    }

    @Test
    public void withoutAClientFolderOnlyTheApiAndTheConfigAreServedAndAssetsFollowThePageOrigin() {
        apiOnly();

        assertEquals(200, status(get("/")));
        assertEquals(404, status(get("/index.html")));
        assertEquals(404, status(get("/nitro-assets/gamedata/FurnitureData.json")));

        FullHttpRequest fromCms = new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, "/configuration/renderer-config.json");
        fromCms.headers().set(HttpHeaderNames.HOST, "hotel.test:8088");
        fromCms.headers().set(HttpHeaderNames.ORIGIN, "https://www.hotel.test");
        EmbeddedChannel channel = new EmbeddedChannel(handler);
        channel.writeInbound(fromCms);
        FullHttpResponse response = channel.readOutbound();
        channel.finish();
        JsonObject renderer = JsonParser.parseString(body(response)).getAsJsonObject();
        assertEquals("https://www.hotel.test", header(response, HttpHeaderNames.ACCESS_CONTROL_ALLOW_ORIGIN));
        assertEquals("https://www.hotel.test/nitro-assets/gamedata", renderer.get("gamedata.url").getAsString());
        assertEquals("http://hotel.test:8088", renderer.get("setup.api.url").getAsString());

        JsonObject state = JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject();
        assertFalse(state.getAsJsonObject("assets").has("dir"));
        assertFalse(state.getAsJsonObject("ui").has("dir"));
    }

    @Test
    public void theAssetsFolderOnDiskBecomesTheBadgeFolder() throws IOException {
        apiOnly();
        File site = temp.newFolder("site-assets");
        File withoutBadges = temp.newFolder("no-badges");
        write(new File(site, AssetsFolder.BADGES_PATH + "/ADM.gif"), "gif");
        String expected = new File(site, AssetsFolder.BADGES_PATH).getAbsolutePath().replace('\\', '/');

        JsonObject before = JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().getAsJsonObject("assets");
        assertFalse(before.has("folder"));
        assertFalse(before.get("badges.usable").getAsBoolean());

        assertEquals(403, status(get("/api/setup/assets-folder?dir=" + encoded(site))));
        assertTrue(check(site.getAbsolutePath()).get("ok").getAsBoolean());
        assertEquals(AssetsFolder.BADGES_UNUSABLE, check(withoutBadges.getAbsolutePath()).get("error").getAsString());
        assertEquals(FolderPaths.NOT_FOUND, check(new File(temp.getRoot(), "missing").getAbsolutePath()).get("error").getAsString());
        assertEquals(FolderPaths.NOT_FOUND, check("").get("error").getAsString());

        FullHttpResponse refused = post("/api/setup", "{\"assets\":{\"dir\":" + json(withoutBadges) + "}}", TOKEN);
        assertEquals(400, status(refused));
        assertEquals(AssetsFolder.BADGES_UNUSABLE, JsonParser.parseString(body(refused)).getAsJsonObject().get("error").getAsString());
        assertFalse(stored.containsKey(AssetsFolder.BADGES_KEY));
        assertFalse(JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().get("completed").getAsBoolean());

        assertEquals(200, status(post("/api/setup", "{\"assets\":{\"dir\":" + json(site) + "}}", TOKEN)));
        assertEquals(expected, stored.get(AssetsFolder.BADGES_KEY));

        JsonObject after = JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().getAsJsonObject("assets");
        assertEquals(site.getAbsolutePath().replace('\\', '/'), after.get("folder").getAsString());
        assertTrue(after.get("badges.usable").getAsBoolean());

        assertEquals(200, status(post("/api/setup", "{}", TOKEN)));
        assertEquals(expected, stored.get(AssetsFolder.BADGES_KEY));
    }

    @Test
    public void aBadgeFolderOutsideTheStockLayoutHasNoAssetsFolder() {
        assertEquals("/srv/www/nitro-assets", AssetsFolder.of("/srv/www/nitro-assets/c_images/album1584/"));
        assertEquals("C:/hotel/assets", AssetsFolder.of("C:\\hotel\\assets\\c_images\\album1584"));
        assertNull(AssetsFolder.of("/srv/www/badges"));
        assertNull(AssetsFolder.of(""));
        assertNull(AssetsFolder.of(null));
    }

    @Test
    public void theSiteFolderOnDiskReceivesPhotosThumbnailsAndVoice() throws IOException {
        apiOnly();
        File site = temp.newFolder("public");
        String usercontent = site.getAbsolutePath().replace('\\', '/') + "/usercontent";
        String origin = "https://www.hotel.test";

        JsonObject before = JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().getAsJsonObject("site");
        assertFalse(before.has("folder"));
        assertFalse(before.get("usable").getAsBoolean());

        assertEquals(403, status(get("/api/setup/site-folder?dir=" + encoded(site))));
        assertTrue(checkSite(site.getAbsolutePath()).get("ok").getAsBoolean());
        assertEquals(FolderPaths.NOT_FOUND, checkSite(new File(temp.getRoot(), "missing").getAbsolutePath()).get("error").getAsString());
        assertFalse(new File(site, "usercontent").exists());

        FullHttpResponse refused = post("/api/setup", "{\"site\":{\"dir\":" + json(new File(temp.getRoot(), "missing")) + "},\"proxy\":{\"ip.header\":\"X-Real-IP\"}}", TOKEN);
        assertEquals(400, status(refused));
        assertEquals(FolderPaths.NOT_FOUND, JsonParser.parseString(body(refused)).getAsJsonObject().get("error").getAsString());
        assertTrue(stored.isEmpty());

        assertEquals(200, status(request(HttpMethod.POST, "/api/setup", "{\"site\":{\"dir\":" + json(site) + "}}", TOKEN, HttpHeaderNames.ORIGIN.toString(), origin)));
        assertEquals(usercontent + "/camera/", stored.get(UiSettings.CAMERA_DIR_KEY));
        assertEquals(usercontent + "/camera/thumbnail/", stored.get(UiSettings.THUMBNAIL_DIR_KEY));
        assertEquals(usercontent + "/voice/", stored.get(UiSettings.VOICE_DIR_KEY));
        assertEquals(usercontent + "/badgeparts", stored.get(SiteFolder.BADGE_PARTS_DIR_KEY));
        assertEquals(usercontent + "/badgeparts/generated/", stored.get(SiteFolder.GROUP_BADGES_DIR_KEY));
        assertEquals(origin + "/usercontent/camera/", stored.get(UiSettings.CAMERA_URL_KEY));
        assertEquals("http://hotel.test:8088/usercontent/voice/", stored.get(SiteFolder.VOICE_URL_KEY));
        assertTrue(new File(site, "usercontent/camera/thumbnail").isDirectory());
        assertTrue(new File(site, "usercontent/voice").isDirectory());
        assertTrue(new File(site, "usercontent/badgeparts/generated").isDirectory());

        JsonObject ui = JsonParser.parseString(body(get("/configuration/ui-config.json"))).getAsJsonObject();
        assertEquals(origin + "/usercontent/camera", ui.get("camera.url").getAsString());
        assertEquals(stored.get(SiteFolder.VOICE_URL_KEY), ui.get("chat.attachments.voice.url").getAsString());

        write(new File(site, "usercontent/camera/7_1.png"), "png");
        assertEquals("png", body(get("/usercontent/camera/7_1.png")));

        JsonObject after = JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().getAsJsonObject("site");
        assertEquals(site.getAbsolutePath().replace('\\', '/'), after.get("folder").getAsString());
        assertTrue(after.get("usable").getAsBoolean());
    }

    @Test
    public void aPhotoFolderOutsideTheStockLayoutOrOnAnotherServerHasNoSiteFolder() {
        assertEquals("/var/www/hotel/public", SiteFolder.of("/var/www/hotel/public/usercontent/camera/"));
        assertEquals("C:/hotel/public", SiteFolder.of("C:\\hotel\\public\\usercontent\\camera"));
        assertNull(SiteFolder.of("/srv/photos"));
        assertNull(SiteFolder.of(""));
        assertNull(SiteFolder.of(null));

        apiOnly();
        stored.put(UiSettings.CAMERA_DIR_KEY, new File(temp.getRoot(), "another-server/public/usercontent/camera").getPath());
        assertFalse(JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().getAsJsonObject("site").has("folder"));
    }

    @Test
    public void theProxyHeaderSeenOnTheRequestIsOfferedAndStored() {
        JsonObject direct = JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().getAsJsonObject("proxy");
        assertEquals("", direct.get("ip.header").getAsString());
        assertEquals(0, direct.getAsJsonArray("ip.headers.seen").size());

        FullHttpResponse behindCloudflare = request(HttpMethod.GET, "/api/setup/state", "", null, "X-Forwarded-For", "203.0.113.7", "CF-Connecting-IP", "203.0.113.7");
        JsonObject proxied = JsonParser.parseString(body(behindCloudflare)).getAsJsonObject().getAsJsonObject("proxy");
        assertEquals("CF-Connecting-IP", proxied.getAsJsonArray("ip.headers.seen").get(0).getAsString());
        assertEquals("X-Forwarded-For", proxied.getAsJsonArray("ip.headers.seen").get(1).getAsString());

        FullHttpResponse refused = post("/api/setup", "{\"proxy\":{\"ip.header\":\"X Bad: 1\"}}", TOKEN);
        assertEquals(400, status(refused));
        assertEquals(SetupApi.INVALID_IP_HEADER, JsonParser.parseString(body(refused)).getAsJsonObject().get("error").getAsString());
        assertTrue(stored.isEmpty());

        assertEquals(200, status(post("/api/setup", "{\"proxy\":{\"ip.header\":\" CF-Connecting-IP \"}}", TOKEN)));
        assertEquals("CF-Connecting-IP", stored.get("ws.nitro.ip.header"));
        assertEquals("CF-Connecting-IP", JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().getAsJsonObject("proxy").get("ip.header").getAsString());

        assertEquals(200, status(post("/api/setup", "{}", TOKEN)));
        assertEquals("CF-Connecting-IP", stored.get("ws.nitro.ip.header"));
        assertEquals(200, status(post("/api/setup", "{\"proxy\":{\"ip.header\":\"\"}}", TOKEN)));
        assertEquals("", stored.get("ws.nitro.ip.header"));
    }

    @Test
    public void theAddressTheBrowserReachedReplacesTheOneSeenBehindAProxy() {
        FullHttpResponse refused = post("/api/setup", "{\"proxy\":{\"public.url\":\"ftp://play.hotel.test\"}}", TOKEN);
        assertEquals(400, status(refused));
        assertEquals(SetupApi.INVALID_PUBLIC_URL, JsonParser.parseString(body(refused)).getAsJsonObject().get("error").getAsString());
        assertTrue(stored.isEmpty());

        assertEquals(200, status(post("/api/setup", "{\"proxy\":{\"public.url\":\"https://play.hotel.test/\"}}", TOKEN)));
        assertEquals("https://play.hotel.test", stored.get(UiSettings.PUBLIC_URL_KEY));

        JsonObject renderer = JsonParser.parseString(body(get("/configuration/renderer-config.json"))).getAsJsonObject();
        assertEquals("https://play.hotel.test", renderer.get("api.url").getAsString());
        assertEquals("https://play.hotel.test", renderer.get("setup.api.url").getAsString());
        JsonObject state = JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject();
        assertEquals("https://play.hotel.test", state.getAsJsonObject("proxy").get("public.url").getAsString());
        assertEquals("https://play.hotel.test", state.getAsJsonObject("discovered").get("base.url").getAsString());
    }

    @Test
    public void thePageHostIsWhitelistedAsSoonAsTheSetupUnlocks() {
        String origin = HttpHeaderNames.ORIGIN.toString();

        request(HttpMethod.GET, "/api/setup/state", "", null, origin, "https://play.hotel.test");
        request(HttpMethod.GET, "/api/setup/state", "", "wrong", origin, "https://play.hotel.test");
        assertTrue(allowedHosts.isEmpty());

        request(HttpMethod.GET, "/api/setup/state", "", TOKEN, origin, "https://play.hotel.test");
        assertEquals(Collections.singletonList("play.hotel.test"), allowedHosts);

        request(HttpMethod.GET, "/api/setup/state", "", TOKEN, origin, "https://not a host");
        assertEquals(Collections.singletonList("play.hotel.test"), allowedHosts);

        assertEquals(200, status(post("/api/setup", "{}", TOKEN)));
        assertEquals(Arrays.asList("play.hotel.test", "hotel.test"), allowedHosts);
    }

    @Test
    public void aDatabaseErrorKeepsTheSetupFromBeingSaved() {
        databaseDown = true;

        assertEquals(500, status(post("/api/setup", "{\"proxy\":{\"ip.header\":\"X-Real-IP\"}}", TOKEN)));
        assertFalse(JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().get("completed").getAsBoolean());
    }

    @Test
    public void aConfigurationThatCannotBeWrittenPutsTheSettingsBack() {
        stored.put("ws.nitro.ip.header", "X-Forwarded-For");
        /* A file where the folder should be: the settings store fine, the files cannot be written. */
        File blocked = new File(new File(temp.getRoot(), "secret.txt"), "configuration");
        settings = new UiSettings(true, "0.0.0.0", 8088, null, null, blocked, "", 2096, "", null, null, null);
        handler = new UiHttpHandler(new SetupApi(new SetupStore(blocked), new SetupAuthorization(TOKEN), settings, false, host -> { }, emulatorSettings), settings);

        FullHttpResponse response = post("/api/setup", "{\"proxy\":{\"ip.header\":\"X-Real-IP\"}}", TOKEN);

        assertEquals(500, status(response));
        assertTrue(body(response).contains("write_failed"));
        assertEquals("X-Forwarded-For", stored.get("ws.nitro.ip.header"));
    }

    @Test
    public void unknownApiAndWrongMethodsAreRejected() {
        assertEquals(404, status(get("/api/nope")));
        assertEquals(405, status(post("/assets/app.js", "", null)));
        assertEquals(204, status(request(HttpMethod.OPTIONS, "/api/setup", "", null)));
        FullHttpResponse head = request(HttpMethod.HEAD, "/assets/app.js", "", null);
        assertEquals(200, status(head));
        assertEquals("", body(head));
        assertEquals("14", header(head, HttpHeaderNames.CONTENT_LENGTH));
    }

    @Test
    public void clientRoutesHaveNoExtensionAndFallBackToTheSpa() {
        assertFalse(UiHttpHandler.lastSegmentHasExtension("/"));
        assertFalse(UiHttpHandler.lastSegmentHasExtension("/setup"));
        assertFalse(UiHttpHandler.lastSegmentHasExtension("/room/1.5/view"));
        assertTrue(UiHttpHandler.lastSegmentHasExtension("/assets/index-1a2b.js"));
        assertTrue(UiHttpHandler.lastSegmentHasExtension("/favicon.ico"));
    }

    private JsonObject check(String dir) {
        return JsonParser.parseString(body(request(HttpMethod.GET, "/api/setup/assets-folder?dir=" + encoded(dir), "", TOKEN))).getAsJsonObject();
    }

    private JsonObject checkSite(String dir) {
        return JsonParser.parseString(body(request(HttpMethod.GET, "/api/setup/site-folder?dir=" + encoded(dir), "", TOKEN))).getAsJsonObject();
    }

    private static String encoded(File dir) {
        return encoded(dir.getAbsolutePath());
    }

    private static String encoded(String dir) {
        try {
            return URLEncoder.encode(dir, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String json(File dir) {
        return new JsonPrimitive(dir.getAbsolutePath()).toString();
    }

    private JsonObject authState(String token) {
        return JsonParser.parseString(body(request(HttpMethod.GET, "/api/setup/state", "", token))).getAsJsonObject().getAsJsonObject("auth");
    }

    private FullHttpResponse get(String uri) {
        return request(HttpMethod.GET, uri, "", null);
    }

    private FullHttpResponse post(String uri, String body, String token) {
        return request(HttpMethod.POST, uri, body, token);
    }

    private FullHttpResponse request(HttpMethod method, String uri, String body, String token, String... headers) {
        FullHttpRequest request = new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, method, uri, Unpooled.copiedBuffer(body, StandardCharsets.UTF_8));
        request.headers().set(HttpHeaderNames.HOST, "hotel.test:8088");
        for (int i = 0; i < headers.length; i += 2) {
            request.headers().set(headers[i], headers[i + 1]);
        }
        if (token != null) {
            request.headers().set(SetupAuthorization.TOKEN_HEADER, token);
        }
        EmbeddedChannel channel = new EmbeddedChannel(handler);
        channel.writeInbound(request);
        FullHttpResponse response = channel.readOutbound();
        channel.finish();
        return response;
    }

    private static int status(FullHttpResponse response) {
        return response.status().code();
    }

    private static String header(FullHttpResponse response, CharSequence name) {
        return response.headers().get(name);
    }

    private static String body(FullHttpResponse response) {
        return response.content().toString(StandardCharsets.UTF_8);
    }

    private static void write(File file, String content) throws IOException {
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }
}
