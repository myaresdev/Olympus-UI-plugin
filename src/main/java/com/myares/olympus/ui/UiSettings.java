package com.myares.olympus.ui;

import com.eu.habbo.core.ConfigurationManager;
import com.myares.olympus.websocket.WebSocketServer;

import java.io.File;

/** Snapshot of the {@code olympus.ui.*} keys plus the emulator keys the served config depends on. */
final class UiSettings {
    static final String ENABLED_KEY = "olympus.ui.enabled";
    static final String HOST_KEY = "olympus.ui.host";
    static final String PORT_KEY = "olympus.ui.port";
    static final String DIR_KEY = "olympus.ui.dir";
    static final String ASSETS_DIR_KEY = "olympus.ui.assets.dir";
    static final String PUBLIC_URL_KEY = "olympus.ui.public.url";

    static final String CAMERA_URL_KEY = "camera.url";
    static final String CAMERA_DIR_KEY = "imager.location.output.camera";
    static final String THUMBNAIL_DIR_KEY = "imager.location.output.thumbnail";
    static final String VOICE_DIR_KEY = "imager.location.output.voice";

    static final String DEFAULT_HOST = "0.0.0.0";
    static final int DEFAULT_PORT = 3000;
    static final String DEFAULT_DIR = "ui";
    static final String DEFAULT_ASSETS_DIR = "ui/nitro-assets";
    static final int DEFAULT_WS_PORT = 2096;

    final boolean enabled;
    final String host;
    final int port;
    final File uiDir;
    final File assetsDir;
    final String publicUrl;
    final int wsPort;
    final String cameraUrl;
    final File cameraDir;
    final File thumbnailDir;
    final File voiceDir;

    private UiSettings(ConfigurationManager config) {
        this(config.getBoolean(ENABLED_KEY, true),
                config.getValue(HOST_KEY, DEFAULT_HOST),
                config.getInt(PORT_KEY, DEFAULT_PORT),
                new File(config.getValue(DIR_KEY, DEFAULT_DIR)),
                new File(config.getValue(ASSETS_DIR_KEY, DEFAULT_ASSETS_DIR)),
                config.getValue(PUBLIC_URL_KEY, ""),
                config.getInt(WebSocketServer.PORT_KEY, DEFAULT_WS_PORT),
                config.getValue(CAMERA_URL_KEY, ""),
                optionalDir(config.getValue(CAMERA_DIR_KEY, "")),
                optionalDir(config.getValue(THUMBNAIL_DIR_KEY, "")),
                optionalDir(config.getValue(VOICE_DIR_KEY, "")));
    }

    UiSettings(boolean enabled, String host, int port, File uiDir, File assetsDir, String publicUrl, int wsPort,
               String cameraUrl, File cameraDir, File thumbnailDir, File voiceDir) {
        this.enabled = enabled;
        this.host = host;
        this.port = port;
        this.uiDir = uiDir;
        this.assetsDir = assetsDir;
        this.publicUrl = publicUrl;
        this.wsPort = wsPort;
        this.cameraUrl = cameraUrl;
        this.cameraDir = cameraDir;
        this.thumbnailDir = thumbnailDir;
        this.voiceDir = voiceDir;
    }

    static UiSettings read(ConfigurationManager config) {
        registerDefaults(config);
        return new UiSettings(config);
    }

    static void registerDefaults(ConfigurationManager config) {
        config.register(ENABLED_KEY, "1");
        config.register(HOST_KEY, DEFAULT_HOST);
        config.register(PORT_KEY, String.valueOf(DEFAULT_PORT));
        config.register(DIR_KEY, DEFAULT_DIR);
        config.register(ASSETS_DIR_KEY, DEFAULT_ASSETS_DIR);
        config.register(PUBLIC_URL_KEY, "");
    }

    File configurationDir() {
        return new File(uiDir, "configuration");
    }

    /** {@code bundled} and {@code gamedata} are the two folders nothing works without. */
    boolean assetsPresent() {
        return new File(assetsDir, "bundled").isDirectory() && new File(assetsDir, "gamedata").isDirectory();
    }

    private static File optionalDir(String path) {
        return path.trim().isEmpty() ? null : new File(path.trim());
    }
}
