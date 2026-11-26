package com.myares.olympus.ui;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import org.junit.Test;

import java.io.IOException;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ConfigTemplatesTest {

    @Test
    public void templatesShipInTheJarAndExposeEveryDiscoverableKey() throws IOException {
        JsonObject renderer = ConfigTemplates.load(ConfigTemplates.RENDERER);
        JsonObject ui = ConfigTemplates.load(ConfigTemplates.UI);
        DiscoveredDefaults defaults = DiscoveredDefaults.from(RequestOrigin.of("localhost:3000", null, null, null, false, 3000), "", false, 2096, "", "", true);

        for (String key : defaults.rendererValues().keySet()) {
            assertTrue("renderer template lacks " + key, renderer.has(key));
        }
        for (String key : defaults.uiValues().keySet()) {
            assertTrue("ui template lacks " + key, ui.has(key));
        }
        assertEquals("arcturus", renderer.get("protocol.dialect").getAsString());
        assertFalse(renderer.get("housekeeping.enabled").getAsBoolean());
        assertEquals("My Hotel", ui.get("hotel.name").getAsString());
        // SnowStorm ships with this plugin, so a fresh setup must not hide the game center button.
        assertTrue(ui.get("game.center.enabled").getAsBoolean());
        assertFalse(renderer.has(ConfigTemplates.SETUP_COMPLETED));
    }

    @Test
    public void applyLeavesTheTemplateUntouchedAndOverridesTopLevelKeys() throws IOException {
        JsonObject template = ConfigTemplates.load(ConfigTemplates.RENDERER);
        String before = template.toString();

        JsonObject applied = ConfigTemplates.apply(template, Collections.singletonMap("socket.url", "wss://x:2096"));
        assertEquals("wss://x:2096", applied.get("socket.url").getAsString());
        assertEquals(before, template.toString());

        JsonObject overrides = new JsonObject();
        overrides.addProperty("hotel.name", "Olympus");
        overrides.add("discord.servers", JsonNull.INSTANCE);
        JsonObject ui = ConfigTemplates.apply(ConfigTemplates.load(ConfigTemplates.UI), overrides);
        assertEquals("Olympus", ui.get("hotel.name").getAsString());
        assertFalse(ui.has("discord.servers"));
        assertEquals(ConfigTemplates.load(ConfigTemplates.UI).toString(), ConfigTemplates.apply(ConfigTemplates.load(ConfigTemplates.UI), (JsonObject) null).toString());
    }

    @Test
    public void markCompletedWritesTheFlagTheUiBootsOn() {
        JsonObject config = new JsonObject();
        assertTrue(ConfigTemplates.markCompleted(config, true).get(ConfigTemplates.SETUP_COMPLETED).getAsBoolean());
        assertFalse(ConfigTemplates.markCompleted(config, false).get(ConfigTemplates.SETUP_COMPLETED).getAsBoolean());
    }
}
