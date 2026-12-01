package com.myares.olympus.ui;

import com.google.gson.JsonObject;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Config values the setup page can propose without asking. Emulator-side URLs hang off the address
 * the browser used to reach this server ({@link RequestOrigin}); site-side URLs (the CMS, the game
 * assets it hosts) hang off the origin of the page that embeds the client.
 */
final class DiscoveredDefaults {
    static final String ASSETS_PATH = "/nitro-assets";
    static final String USERCONTENT_PATH = "/usercontent";

    private final String baseUrl;
    private final String siteUrl;
    private final String assetsBase;
    private final String socketUrl;
    private final String cameraUrl;

    private DiscoveredDefaults(String baseUrl, String siteUrl, String assetsBase, String socketUrl, String cameraUrl) {
        this.baseUrl = baseUrl;
        this.siteUrl = siteUrl;
        this.assetsBase = assetsBase;
        this.socketUrl = socketUrl;
        this.cameraUrl = cameraUrl;
    }

    /**
     * @param origin       address the browser used, proxy headers already applied
     * @param publicUrl    {@code olympus.ui.public.url}; when set it replaces scheme, host and port
     * @param cameraUrl    emulator {@code camera.url}; empty means "serve the photos from here"
     * @param siteUrl      origin of the page embedding the client (the web server / CMS); empty means "same as this server"
     * @param servesAssets whether this server hosts the game assets itself; otherwise the site does
     */
    static DiscoveredDefaults from(RequestOrigin origin, String publicUrl, boolean wsTls, int wsPort, String cameraUrl, String siteUrl, boolean servesAssets) {
        String base = publicUrl == null || publicUrl.trim().isEmpty() ? origin.baseUrl() : stripTrailingSlash(publicUrl.trim());
        String site = siteUrl == null || siteUrl.trim().isEmpty() ? base : stripTrailingSlash(siteUrl.trim());
        String assets = servesAssets ? base : site;
        String socket = socketOrigin(origin, publicUrl).socketUrl(wsTls, wsPort);
        String camera = cameraUrl == null || cameraUrl.trim().isEmpty()
                ? base + USERCONTENT_PATH + "/camera"
                : stripTrailingSlash(cameraUrl.trim());
        return new DiscoveredDefaults(base, site, assets, socket, camera);
    }

    /* A socket on the local address only opens on the emulator's machine: behind a proxy that forwards no host it hangs off the public address. */
    private static RequestOrigin socketOrigin(RequestOrigin origin, String publicUrl) {
        if (!origin.loopback() || publicUrl == null || publicUrl.trim().isEmpty()) {
            return origin;
        }
        try {
            URI uri = new URI(publicUrl.trim());
            if (uri.getScheme() == null || uri.getHost() == null) {
                return origin;
            }
            return new RequestOrigin(uri.getScheme().toLowerCase(), hostOf(uri.getHost(), origin.host), -1);
        } catch (URISyntaxException e) {
            return origin;
        }
    }

    String baseUrl() {
        return baseUrl;
    }

    String siteUrl() {
        return siteUrl;
    }

    String assetsUrl() {
        return assetsBase + ASSETS_PATH;
    }

    /** Where the website publishes the photos stored below its public folder. */
    String siteCameraUrl() {
        return siteUrl + USERCONTENT_PATH + "/camera/";
    }

    /** The client only plays voice messages whose address starts with this one. */
    String voiceUrl() {
        return baseUrl + USERCONTENT_PATH + "/voice/";
    }

    Map<String, String> rendererValues() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("socket.url", socketUrl);
        values.put("api.url", baseUrl);
        values.put("setup.api.url", baseUrl);
        values.put("asset.url", assetsUrl() + "/bundled");
        values.put("image.library.url", assetsUrl() + "/c_images/");
        values.put("hof.furni.url", assetsUrl() + "/dcr/hof_furni");
        values.put("images.url", assetsUrl() + "/images");
        values.put("gamedata.url", assetsUrl() + "/gamedata");
        values.put("sounds.url", assetsUrl() + "/sounds/%sample%.mp3");
        return values;
    }

    Map<String, String> uiValues() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("url.prefix", siteUrl);
        values.put("camera.url", cameraUrl);
        values.put("thumbnails.url", cameraUrl + "/thumbnail/%thumbnail%.png");
        values.put("chat.attachments.voice.url", voiceUrl());
        return values;
    }

    JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("base.url", baseUrl);
        json.addProperty("site.url", siteUrl);
        json.addProperty("assets.url", assetsUrl());
        json.add("renderer", toJson(rendererValues()));
        json.add("ui", toJson(uiValues()));
        return json;
    }

    private static JsonObject toJson(Map<String, String> values) {
        JsonObject json = new JsonObject();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            json.addProperty(entry.getKey(), entry.getValue());
        }
        return json;
    }

    /** Host without the port; IPv6 literals keep their brackets stripped so they can be re-bracketed. */
    static String hostOf(String hostHeader, String fallback) {
        if (hostHeader == null) {
            return fallback;
        }
        String value = hostHeader.trim();
        if (value.isEmpty()) {
            return fallback;
        }
        if (value.startsWith("[")) {
            int end = value.indexOf(']');
            return end > 1 ? value.substring(1, end) : fallback;
        }
        int colon = value.indexOf(':');
        if (colon == 0) {
            return fallback;
        }
        return colon < 0 ? value : value.substring(0, colon);
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
