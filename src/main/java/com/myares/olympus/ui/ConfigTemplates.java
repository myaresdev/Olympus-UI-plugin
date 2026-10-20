package com.myares.olympus.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * The two Nitro config files shipped inside the jar, with every host-specific value pointing at
 * {@code 127.0.0.1}. The setup page replaces those values; everything else is the UI's default.
 */
final class ConfigTemplates {
    static final String RENDERER = "renderer-config.json";
    static final String UI = "ui-config.json";
    static final String SETUP_COMPLETED = "setup.completed";

    private static final String RESOURCE_PREFIX = "/templates/";

    private ConfigTemplates() {
    }

    static JsonObject load(String name) throws IOException {
        try (InputStream in = ConfigTemplates.class.getResourceAsStream(RESOURCE_PREFIX + name)) {
            if (in == null) {
                throw new IOException("template " + name + " is missing from the plugin jar");
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    static JsonObject apply(JsonObject template, Map<String, String> values) {
        JsonObject result = template.deepCopy();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            result.addProperty(entry.getKey(), entry.getValue());
        }
        return result;
    }

    /** Overrides are merged key by key at the top level; a JSON null removes the key. */
    static JsonObject apply(JsonObject template, JsonObject overrides) {
        JsonObject result = template.deepCopy();
        if (overrides == null) {
            return result;
        }
        for (Map.Entry<String, JsonElement> entry : overrides.entrySet()) {
            if (entry.getValue() == null || entry.getValue().isJsonNull()) {
                result.remove(entry.getKey());
            } else {
                result.add(entry.getKey(), entry.getValue().deepCopy());
            }
        }
        return result;
    }

    static JsonObject markCompleted(JsonObject config, boolean completed) {
        config.addProperty(SETUP_COMPLETED, completed);
        return config;
    }
}
