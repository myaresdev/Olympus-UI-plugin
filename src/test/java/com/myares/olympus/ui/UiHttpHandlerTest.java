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
    private String badgeFolder = "";
    private final AssetsFolder.BadgeSetting badgeSetting = new AssetsFolder.BadgeSetting() {
        @Override
        public String current() {
            return badgeFolder;
        }

        @Override
        public void store(String directory) {
            badgeFolder = directory;
        }
    };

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

        UiSettings settings = new UiSettings(true, "0.0.0.0", 8088, uiDir, assets, new File(uiDir, "configuration"), "", 2096, "", camera, null, null);
        SetupStore store = new SetupStore(settings.configurationDir);
        SetupApi api = new SetupApi(store, new SetupAuthorization(TOKEN), settings, false, host -> { }, badgeSetting);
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
        UiSettings apiOnly = new UiSettings(true, "0.0.0.0", 8088, null, null, temp.getRoot(), "", 2096, "", null, null, null);
        handler = new UiHttpHandler(new SetupApi(new SetupStore(temp.getRoot()), new SetupAuthorization(TOKEN), apiOnly, false, host -> { }, badgeSetting), apiOnly);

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
        UiSettings apiOnly = new UiSettings(true, "0.0.0.0", 8088, null, null, temp.getRoot(), "", 2096, "", null, null, null);
        handler = new UiHttpHandler(new SetupApi(new SetupStore(temp.getRoot()), new SetupAuthorization(TOKEN), apiOnly, false, host -> { }, badgeSetting), apiOnly);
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
        assertEquals(AssetsFolder.NOT_FOUND, check(new File(temp.getRoot(), "missing").getAbsolutePath()).get("error").getAsString());
        assertEquals(AssetsFolder.NOT_FOUND, check("").get("error").getAsString());

        FullHttpResponse refused = post("/api/setup", "{\"assets\":{\"dir\":" + json(withoutBadges) + "}}", TOKEN);
        assertEquals(400, status(refused));
        assertEquals(AssetsFolder.BADGES_UNUSABLE, JsonParser.parseString(body(refused)).getAsJsonObject().get("error").getAsString());
        assertEquals("", badgeFolder);
        assertFalse(JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().get("completed").getAsBoolean());

        assertEquals(200, status(post("/api/setup", "{\"assets\":{\"dir\":" + json(site) + "}}", TOKEN)));
        assertEquals(expected, badgeFolder);

        JsonObject after = JsonParser.parseString(body(get("/api/setup/state"))).getAsJsonObject().getAsJsonObject("assets");
        assertEquals(site.getAbsolutePath().replace('\\', '/'), after.get("folder").getAsString());
        assertTrue(after.get("badges.usable").getAsBoolean());

        assertEquals(200, status(post("/api/setup", "{}", TOKEN)));
        assertEquals(expected, badgeFolder);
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

    private FullHttpResponse request(HttpMethod method, String uri, String body, String token) {
        FullHttpRequest request = new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, method, uri, Unpooled.copiedBuffer(body, StandardCharsets.UTF_8));
        request.headers().set(HttpHeaderNames.HOST, "hotel.test:8088");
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
