package com.myares.olympus.pluginui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The "ui" entry of a plugin.json. Only the files named here ever leave the jar, and only from
 * its ui/ folder: a plugin cannot be made to hand out its classes or its configuration.
 */
final class PluginUiManifest {
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9-]{0,39}");
    private static final Pattern PATH = Pattern.compile("ui/[A-Za-z0-9._/-]{1,110}");
    private static final Map<String, String> CONTENT_TYPES = new HashMap<>();

    static {
        CONTENT_TYPES.put("js", "text/javascript");
        CONTENT_TYPES.put("mjs", "text/javascript");
        CONTENT_TYPES.put("css", "text/css");
        CONTENT_TYPES.put("json", "application/json");
        CONTENT_TYPES.put("png", "image/png");
        CONTENT_TYPES.put("gif", "image/gif");
        CONTENT_TYPES.put("jpg", "image/jpeg");
        CONTENT_TYPES.put("jpeg", "image/jpeg");
        CONTENT_TYPES.put("webp", "image/webp");
        CONTENT_TYPES.put("svg", "image/svg+xml");
    }

    final String id;
    final int api;
    final String entry;
    /* The entry first, then the other files in the order they are declared. */
    final List<String> files;

    private PluginUiManifest(String id, int api, String entry, List<String> files) {
        this.id = id;
        this.api = api;
        this.entry = entry;
        this.files = Collections.unmodifiableList(files);
    }

    /**
     * Null when the plugin declares no interface.
     *
     * @throws IllegalArgumentException with the reason, when it declares one that cannot be served
     */
    static PluginUiManifest parse(String pluginJson) {
        JsonElement root;

        try {
            root = new JsonParser().parse(pluginJson);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("plugin.json is not valid JSON");
        }

        if (root == null || !root.isJsonObject() || !root.getAsJsonObject().has("ui")) {
            return null;
        }

        JsonElement declared = root.getAsJsonObject().get("ui");

        if (!declared.isJsonObject()) {
            throw new IllegalArgumentException("\"ui\" must be an object");
        }

        JsonObject ui = declared.getAsJsonObject();
        String id = string(ui, "id");

        if (!ID.matcher(id).matches()) {
            throw new IllegalArgumentException("\"ui.id\" must be 1 to 40 characters of a-z, 0-9 and -, not starting with -");
        }

        int api = integer(ui, "api");

        if (api < 1) {
            throw new IllegalArgumentException("\"ui.api\" must be the version of the client API the module was written for, 1 or more");
        }

        String entry = path(string(ui, "entry"));

        if (!"text/javascript".equals(contentType(entry))) {
            throw new IllegalArgumentException("\"ui.entry\" must be a .js or .mjs file");
        }

        Set<String> files = new LinkedHashSet<>();
        files.add(entry);

        if (ui.has("files")) {
            if (!ui.get("files").isJsonArray()) {
                throw new IllegalArgumentException("\"ui.files\" must be a list of paths");
            }

            for (JsonElement element : ui.get("files").getAsJsonArray()) {
                if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                    throw new IllegalArgumentException("\"ui.files\" must be a list of paths");
                }

                files.add(path(element.getAsString()));
            }
        }

        if (files.size() > PluginUi.MAX_FILES) {
            throw new IllegalArgumentException("\"ui.files\" lists more than " + PluginUi.MAX_FILES + " files");
        }

        return new PluginUiManifest(id, api, entry, new ArrayList<>(files));
    }

    /** What the browser is told a file is, or null for an extension a module may not carry. */
    static String contentType(String path) {
        int dot = path.lastIndexOf('.');

        if (dot < 0 || dot < path.lastIndexOf('/')) {
            return null;
        }

        return CONTENT_TYPES.get(path.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    private static String path(String value) {
        if (!PATH.matcher(value).matches() || value.contains("..") || value.contains("//") || value.endsWith("/")) {
            throw new IllegalArgumentException("\"" + value + "\" is not a file under ui/ (letters, digits, . _ - and / only)");
        }

        if (contentType(value) == null) {
            throw new IllegalArgumentException("\"" + value + "\" is not a file type a module may carry (js, mjs, css, json, png, gif, jpg, webp, svg)");
        }

        return value;
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);

        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("\"ui." + key + "\" is missing");
        }

        return value.getAsString();
    }

    private static int integer(JsonObject object, String key) {
        JsonElement value = object.get(key);

        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("\"ui." + key + "\" is missing");
        }

        double number = value.getAsDouble();

        if (number != Math.rint(number) || number > Integer.MAX_VALUE || number < Integer.MIN_VALUE) {
            throw new IllegalArgumentException("\"ui." + key + "\" must be a whole number");
        }

        return (int) number;
    }
}
