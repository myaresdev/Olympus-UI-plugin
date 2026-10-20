package com.myares.olympus.ui;

import com.google.gson.JsonObject;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;

public class DiscoveredDefaultsTest {

    @Test
    public void everythingHangsOffTheHostTheBrowserUsed() {
        DiscoveredDefaults defaults = DiscoveredDefaults.from("192.168.1.20:3000", false, 3000, "", false, 2096, "");
        Map<String, String> renderer = defaults.rendererValues();
        Map<String, String> ui = defaults.uiValues();

        assertEquals("http://192.168.1.20:3000", defaults.baseUrl());
        assertEquals("ws://192.168.1.20:2096", renderer.get("socket.url"));
        assertEquals("http://192.168.1.20:3000", renderer.get("api.url"));
        assertEquals("http://192.168.1.20:3000/nitro-assets/bundled", renderer.get("asset.url"));
        assertEquals("http://192.168.1.20:3000/nitro-assets/c_images/", renderer.get("image.library.url"));
        assertEquals("http://192.168.1.20:3000/nitro-assets/dcr/hof_furni", renderer.get("hof.furni.url"));
        assertEquals("http://192.168.1.20:3000/nitro-assets/gamedata", renderer.get("gamedata.url"));
        assertEquals("http://192.168.1.20:3000/nitro-assets/sounds/%sample%.mp3", renderer.get("sounds.url"));
        assertEquals("http://192.168.1.20:3000", ui.get("url.prefix"));
        assertEquals("http://192.168.1.20:3000/usercontent/camera", ui.get("camera.url"));
        assertEquals("http://192.168.1.20:3000/usercontent/camera/thumbnail/%thumbnail%.png", ui.get("thumbnails.url"));
        assertEquals("http://192.168.1.20:3000/usercontent/voice/", ui.get("chat.attachments.voice.url"));
    }

    @Test
    public void publicUrlAndTlsOverrideSchemeHostAndPort() {
        DiscoveredDefaults defaults = DiscoveredDefaults.from("play.hotel.example", true, 3000, "https://play.hotel.example/", true, 2096, "https://cdn.hotel.example/camera/");

        assertEquals("https://play.hotel.example", defaults.baseUrl());
        assertEquals("wss://play.hotel.example:2096", defaults.rendererValues().get("socket.url"));
        assertEquals("https://play.hotel.example/nitro-assets/bundled", defaults.rendererValues().get("asset.url"));
        assertEquals("https://cdn.hotel.example/camera", defaults.uiValues().get("camera.url"));
        assertEquals("https://cdn.hotel.example/camera/thumbnail/%thumbnail%.png", defaults.uiValues().get("thumbnails.url"));
    }

    @Test
    public void hostHeaderParsingCoversPortsIpv6AndGarbage() {
        assertEquals("localhost", DiscoveredDefaults.hostOf("localhost:3000", "x"));
        assertEquals("localhost", DiscoveredDefaults.hostOf(" localhost ", "x"));
        assertEquals("::1", DiscoveredDefaults.hostOf("[::1]:3000", "x"));
        assertEquals("x", DiscoveredDefaults.hostOf(null, "x"));
        assertEquals("x", DiscoveredDefaults.hostOf("", "x"));
        assertEquals("x", DiscoveredDefaults.hostOf(":3000", "x"));
        assertEquals("x", DiscoveredDefaults.hostOf("[", "x"));

        DiscoveredDefaults v6 = DiscoveredDefaults.from("[::1]:3000", false, 3000, "", false, 2096, "");
        assertEquals("http://[::1]:3000", v6.baseUrl());
        assertEquals("ws://[::1]:2096", v6.rendererValues().get("socket.url"));
    }

    @Test
    public void jsonCarriesBothValueSets() {
        JsonObject json = DiscoveredDefaults.from(null, false, 3000, "", false, 2096, "").toJson();

        assertEquals("http://127.0.0.1:3000", json.get("base.url").getAsString());
        assertEquals("http://127.0.0.1:3000/nitro-assets", json.get("assets.url").getAsString());
        assertEquals("ws://127.0.0.1:2096", json.getAsJsonObject("renderer").get("socket.url").getAsString());
        assertEquals("http://127.0.0.1:3000/usercontent/camera", json.getAsJsonObject("ui").get("camera.url").getAsString());
    }
}
