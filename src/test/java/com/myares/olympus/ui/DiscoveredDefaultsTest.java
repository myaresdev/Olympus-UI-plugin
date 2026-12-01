package com.myares.olympus.ui;

import com.google.gson.JsonObject;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;

public class DiscoveredDefaultsTest {

    @Test
    public void everythingHangsOffTheHostTheBrowserUsed() {
        DiscoveredDefaults defaults = DiscoveredDefaults.from(RequestOrigin.of("192.168.1.20:8088", null, null, null, false, 8088), "", false, 2096, "", "", true);
        Map<String, String> renderer = defaults.rendererValues();
        Map<String, String> ui = defaults.uiValues();

        assertEquals("http://192.168.1.20:8088", defaults.baseUrl());
        assertEquals("ws://192.168.1.20:2096", renderer.get("socket.url"));
        assertEquals("http://192.168.1.20:8088", renderer.get("api.url"));
        assertEquals("http://192.168.1.20:8088/nitro-assets/bundled", renderer.get("asset.url"));
        assertEquals("http://192.168.1.20:8088/nitro-assets/c_images/", renderer.get("image.library.url"));
        assertEquals("http://192.168.1.20:8088/nitro-assets/dcr/hof_furni", renderer.get("hof.furni.url"));
        assertEquals("http://192.168.1.20:8088/nitro-assets/gamedata", renderer.get("gamedata.url"));
        assertEquals("http://192.168.1.20:8088/nitro-assets/sounds/%sample%.mp3", renderer.get("sounds.url"));
        assertEquals("http://192.168.1.20:8088", ui.get("url.prefix"));
        assertEquals("http://192.168.1.20:8088/usercontent/camera", ui.get("camera.url"));
        assertEquals("http://192.168.1.20:8088/usercontent/camera/thumbnail/%thumbnail%.png", ui.get("thumbnails.url"));
        assertEquals("http://192.168.1.20:8088/usercontent/voice/", ui.get("chat.attachments.voice.url"));
    }

    @Test
    public void publicUrlAndTlsOverrideSchemeHostAndPort() {
        DiscoveredDefaults defaults = DiscoveredDefaults.from(RequestOrigin.of("play.hotel.example", null, null, null, true, 8088), "https://play.hotel.example/", true, 2096, "https://cdn.hotel.example/camera/", "", true);

        assertEquals("https://play.hotel.example", defaults.baseUrl());
        assertEquals("wss://play.hotel.example:2096", defaults.rendererValues().get("socket.url"));
        assertEquals("https://play.hotel.example/nitro-assets/bundled", defaults.rendererValues().get("asset.url"));
        assertEquals("https://cdn.hotel.example/camera", defaults.uiValues().get("camera.url"));
        assertEquals("https://cdn.hotel.example/camera/thumbnail/%thumbnail%.png", defaults.uiValues().get("thumbnails.url"));
    }

    @Test
    public void theSocketFollowsThePublicUrlWhenTheProxyForwardsNoHost() {
        RequestOrigin hidden = RequestOrigin.of("127.0.0.1:8088", null, null, null, false, 8088);

        assertEquals("wss://hotel.example:2096", socketUrl(hidden, "https://hotel.example/emu"));
        assertEquals("ws://203.0.113.9:2096", socketUrl(hidden, "http://203.0.113.9:8088/"));
        assertEquals("ws://[2001:db8::1]:2096", socketUrl(hidden, "http://[2001:db8::1]:8088"));
        assertEquals("ws://127.0.0.1:2096", socketUrl(hidden, ""));
        assertEquals("ws://127.0.0.1:2096", socketUrl(hidden, "https://not a host"));
        assertEquals("ws://192.168.1.20:2096", socketUrl(RequestOrigin.of("192.168.1.20:8088", null, null, null, false, 8088), "https://hotel.example/emu"));
    }

    private static String socketUrl(RequestOrigin origin, String publicUrl) {
        return DiscoveredDefaults.from(origin, publicUrl, false, 2096, "", "", false).rendererValues().get("socket.url");
    }

    @Test
    public void hostHeaderParsingCoversPortsIpv6AndGarbage() {
        assertEquals("localhost", DiscoveredDefaults.hostOf("localhost:8088", "x"));
        assertEquals("localhost", DiscoveredDefaults.hostOf(" localhost ", "x"));
        assertEquals("::1", DiscoveredDefaults.hostOf("[::1]:8088", "x"));
        assertEquals("x", DiscoveredDefaults.hostOf(null, "x"));
        assertEquals("x", DiscoveredDefaults.hostOf("", "x"));
        assertEquals("x", DiscoveredDefaults.hostOf(":8088", "x"));
        assertEquals("x", DiscoveredDefaults.hostOf("[", "x"));

        DiscoveredDefaults v6 = DiscoveredDefaults.from(RequestOrigin.of("[::1]:8088", null, null, null, false, 8088), "", false, 2096, "", "", true);
        assertEquals("http://[::1]:8088", v6.baseUrl());
        assertEquals("ws://[::1]:2096", v6.rendererValues().get("socket.url"));
    }

    @Test
    public void siteSideUrlsFollowThePageOriginUnlessThisServerHostsTheAssets() {
        RequestOrigin origin = RequestOrigin.of("emu.hotel.example:8088", null, null, null, false, 8088);
        DiscoveredDefaults viaSite = DiscoveredDefaults.from(origin, "", false, 2096, "https://www.hotel.example/usercontent/camera", "https://www.hotel.example", false);
        DiscoveredDefaults hostedHere = DiscoveredDefaults.from(origin, "", false, 2096, "", "https://www.hotel.example/", true);

        assertEquals("https://www.hotel.example", viaSite.siteUrl());
        assertEquals("https://www.hotel.example/nitro-assets", viaSite.assetsUrl());
        assertEquals("https://www.hotel.example/nitro-assets/gamedata", viaSite.rendererValues().get("gamedata.url"));
        assertEquals("https://www.hotel.example", viaSite.uiValues().get("url.prefix"));
        assertEquals("http://emu.hotel.example:8088", viaSite.rendererValues().get("api.url"));
        assertEquals("http://emu.hotel.example:8088", viaSite.rendererValues().get("setup.api.url"));
        assertEquals("http://emu.hotel.example:8088/usercontent/voice/", viaSite.uiValues().get("chat.attachments.voice.url"));
        assertEquals("https://www.hotel.example", viaSite.toJson().get("site.url").getAsString());

        assertEquals("http://emu.hotel.example:8088/nitro-assets", hostedHere.assetsUrl());
        assertEquals("https://www.hotel.example", hostedHere.uiValues().get("url.prefix"));
    }

    @Test
    public void jsonCarriesBothValueSets() {
        JsonObject json = DiscoveredDefaults.from(RequestOrigin.of(null, null, null, null, false, 8088), "", false, 2096, "", "", true).toJson();

        assertEquals("http://127.0.0.1:8088", json.get("base.url").getAsString());
        assertEquals("http://127.0.0.1:8088/nitro-assets", json.get("assets.url").getAsString());
        assertEquals("ws://127.0.0.1:2096", json.getAsJsonObject("renderer").get("socket.url").getAsString());
        assertEquals("http://127.0.0.1:8088/usercontent/camera", json.getAsJsonObject("ui").get("camera.url").getAsString());
    }
}
