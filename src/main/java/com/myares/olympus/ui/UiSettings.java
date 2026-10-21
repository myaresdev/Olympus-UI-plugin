package com.myares.olympus.ui;

import com.eu.habbo.core.ConfigurationManager;
import com.myares.olympus.settings.SettingDefaults;
import com.myares.olympus.websocket.WebSocketServer;

import java.io.File;

/** Snapshot of the {@code olympus.ui.*} keys plus the emulator keys the served config depends on. */
final class UiSettings {
    static final String ENABLED_KEY = "olympus.ui.enabled";
    static final String HOST_KEY = "olympus.ui.host";
    static final String PORT_KEY = "olympus.ui.port";
    static final String DIR_KEY = "olympus.ui.dir";
    static final String ASSETS_DIR_KEY = "olympus.ui.assets.dir";
    static final String CONFIGURATION_DIR_KEY = "olympus.ui.configuration.dir";
    static final String PUBLIC_URL_KEY = "olympus.ui.public.url";
    static final String SETUP_MIN_RANK_KEY = "olympus.ui.setup.min.rank";

    static final String CAMERA_URL_KEY = "camera.url";
    static final String CAMERA_DIR_KEY = "imager.location.output.camera";
    static final String THUMBNAIL_DIR_KEY = "imager.location.output.thumbnail";
    static final String VOICE_DIR_KEY = "imager.location.output.voice";

    static final String DEFAULT_HOST = "0.0.0.0";
    static final int DEFAULT_PORT = 8088;
    /** The client and its assets belong to the web server; the plugin only serves them when a folder is configured. */
    static final String DEFAULT_DIR = "";
    static final String DEFAULT_ASSETS_DIR = "";
    static final String DEFAULT_CONFIGURATION_DIR = "plugins/olympus-ui";
    static final int DEFAULT_WS_PORT = 2096;
    static final int DEFAULT_SETUP_MIN_RANK = 7;

    final boolean enabled;
    final String host;
    final int port;
    final File uiDir;
    final File assetsDir;
    final File configurationDir;
    final String publicUrl;
    final int wsPort;
    final String cameraUrl;
    final File cameraDir;
    final File thumbnailDir;
    final File voiceDir;
    final int setupMinRank;

    private UiSettings(ConfigurationManager config) {
        this(config.getBoolean(ENABLED_KEY, true),
                config.getValue(HOST_KEY, DEFAULT_HOST),
                config.getInt(PORT_KEY, DEFAULT_PORT),
                optionalDir(config.getValue(DIR_KEY, DEFAULT_DIR)),
                optionalDir(config.getValue(ASSETS_DIR_KEY, DEFAULT_ASSETS_DIR)),
                new File(config.getValue(CONFIGURATION_DIR_KEY, DEFAULT_CONFIGURATION_DIR)),
                config.getValue(PUBLIC_URL_KEY, ""),
                config.getInt(WebSocketServer.PORT_KEY, DEFAULT_WS_PORT),
                config.getValue(CAMERA_URL_KEY, ""),
                optionalDir(config.getValue(CAMERA_DIR_KEY, "")),
                optionalDir(config.getValue(THUMBNAIL_DIR_KEY, "")),
                optionalDir(config.getValue(VOICE_DIR_KEY, "")),
                config.getInt(SETUP_MIN_RANK_KEY, DEFAULT_SETUP_MIN_RANK));
    }

    UiSettings(boolean enabled, String host, int port, File uiDir, File assetsDir, File configurationDir, String publicUrl, int wsPort,
               String cameraUrl, File cameraDir, File thumbnailDir, File voiceDir) {
        this(enabled, host, port, uiDir, assetsDir, configurationDir, publicUrl, wsPort, cameraUrl, cameraDir, thumbnailDir, voiceDir, DEFAULT_SETUP_MIN_RANK);
    }

    UiSettings(boolean enabled, String host, int port, File uiDir, File assetsDir, File configurationDir, String publicUrl, int wsPort,
               String cameraUrl, File cameraDir, File thumbnailDir, File voiceDir, int setupMinRank) {
        this.enabled = enabled;
        this.host = host;
        this.port = port;
        this.uiDir = uiDir;
        this.assetsDir = assetsDir;
        this.configurationDir = configurationDir;
        this.publicUrl = publicUrl;
        this.wsPort = wsPort;
        this.cameraUrl = cameraUrl;
        this.cameraDir = cameraDir;
        this.thumbnailDir = thumbnailDir;
        this.voiceDir = voiceDir;
        this.setupMinRank = setupMinRank;
    }

    static UiSettings read(ConfigurationManager config) {
        registerDefaults(config);
        return new UiSettings(config);
    }

    static void registerDefaults(ConfigurationManager config) {
        SettingDefaults.register(config, ENABLED_KEY, "1");
        SettingDefaults.register(config, HOST_KEY, DEFAULT_HOST);
        SettingDefaults.register(config, PORT_KEY, String.valueOf(DEFAULT_PORT));
        SettingDefaults.register(config, DIR_KEY, DEFAULT_DIR);
        SettingDefaults.register(config, ASSETS_DIR_KEY, DEFAULT_ASSETS_DIR);
        SettingDefaults.register(config, CONFIGURATION_DIR_KEY, DEFAULT_CONFIGURATION_DIR);
        SettingDefaults.register(config, PUBLIC_URL_KEY, "");
        SettingDefaults.register(config, SETUP_MIN_RANK_KEY, String.valueOf(DEFAULT_SETUP_MIN_RANK));
    }

    boolean servesClient() {
        return uiDir != null;
    }

    boolean servesAssets() {
        return assetsDir != null;
    }

    /** {@code bundled} and {@code gamedata} are the two folders nothing works without. */
    boolean assetsPresent() {
        return assetsDir != null && new File(assetsDir, "bundled").isDirectory() && new File(assetsDir, "gamedata").isDirectory();
    }

    private static File optionalDir(String path) {
        return path.trim().isEmpty() ? null : new File(path.trim());
    }
}
