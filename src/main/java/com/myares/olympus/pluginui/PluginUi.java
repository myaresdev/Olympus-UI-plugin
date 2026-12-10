package com.myares.olympus.pluginui;

/**
 * Interfaces that belong to other plugins. A plugin jar may carry a client module, a JavaScript
 * file with its pictures, and declare it in its own plugin.json:
 *
 *   "ui": { "id": "my-plugin", "api": 1, "entry": "ui/panel.js", "files": ["ui/img/a.png"] }
 *
 * The client asks once after login (REQUEST) and gets the declared files over the game socket
 * (FILE, then MODULES): nothing is served over http, so there is no address to configure and no
 * file a visitor could fetch without an account. Without that plugin there is no module and the
 * client stays as it is.
 *
 * From then on the module and its plugin talk through one text channel. The client sends SEND
 * (module id, text) and the plugin's main class receives it in
 * {@code public void olympusUiMessage(Habbo habbo, String text)}; the plugin answers with a
 * ServerMessage of header MESSAGE carrying the same two strings. Plugin jars do not see each
 * other's classes: the contract is these names and numbers, nothing is linked.
 */
public final class PluginUi {
    /* client -> server */
    public static final int REQUEST = 9480;
    public static final int SEND = 9481;

    /* server -> client */
    public static final int FILE = 9480;
    public static final int MODULES = 9481;
    public static final int MESSAGE = 9482;

    public static final String MANIFEST = "plugin.json";
    public static final String METHOD = "olympusUiMessage";

    /* A packet string carries its length in two bytes: a file travels as base64 pieces below that. */
    static final int CHUNK_CHARS = 48000;
    static final int MAX_FILE_BYTES = 1024 * 1024;
    static final int MAX_MODULE_BYTES = 4 * 1024 * 1024;
    static final int MAX_FILES = 64;
    static final int MAX_TEXT_CHARS = 4096;

    private PluginUi() {
    }
}
