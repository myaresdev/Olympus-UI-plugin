package com.myares.olympus.ui;

import com.google.gson.JsonObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SetupStoreTest {
    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void saveCreatesTheFolderWritesBothFilesAndFlagsCompletion() throws IOException {
        SetupStore store = new SetupStore(new File(temp.getRoot(), "ui/configuration"));
        assertFalse(store.isCompleted());
        assertTrue(store.isWritable());
        assertNull(store.read(ConfigTemplates.RENDERER));

        JsonObject renderer = new JsonObject();
        renderer.addProperty("socket.url", "ws://h:2096");
        JsonObject ui = new JsonObject();
        ui.addProperty("hotel.name", "Test");
        store.save(renderer, ui, DiscoveredDefaults.from(RequestOrigin.of("h:3000", null, null, null, false, 3000), "", false, 2096, "", "", true));

        assertTrue(store.isCompleted());
        assertEquals("ws://h:2096", store.read(ConfigTemplates.RENDERER).get("socket.url").getAsString());
        assertTrue(store.read(ConfigTemplates.RENDERER).get(ConfigTemplates.SETUP_COMPLETED).getAsBoolean());
        assertEquals("Test", store.read(ConfigTemplates.UI).get("hotel.name").getAsString());
        assertEquals("http://h:3000", store.read(SetupStore.SETUP_FILE).get("base.url").getAsString());
        assertFalse(new File(store.directory(), ConfigTemplates.RENDERER + ".tmp").exists());

        store.reset();
        assertFalse(store.isCompleted());
        assertFalse(new File(store.directory(), SetupStore.SETUP_FILE).exists());
    }

    @Test
    public void onlyOneFileMeansNotCompletedAndBrokenJsonReadsAsNull() throws IOException {
        File dir = temp.newFolder("configuration");
        SetupStore store = new SetupStore(dir);
        java.nio.file.Files.write(new File(dir, ConfigTemplates.RENDERER).toPath(), "{not json".getBytes("UTF-8"));

        assertFalse(store.isCompleted());
        assertNull(store.read(ConfigTemplates.RENDERER));
    }
}
