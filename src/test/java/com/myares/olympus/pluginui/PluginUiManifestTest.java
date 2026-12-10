package com.myares.olympus.pluginui;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class PluginUiManifestTest {
    private static String plugin(String ui) {
        return "{\"main\":\"a.B\",\"name\":\"Test\",\"author\":\"x\"" + (ui == null ? "" : ",\"ui\":" + ui) + "}";
    }

    private static void refused(String ui, String reasonPart) {
        try {
            PluginUiManifest.parse(plugin(ui));
            fail("accepted: " + ui);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(reasonPart));
        }
    }

    @Test
    public void aPluginWithoutTheEntryDeclaresNothing() {
        assertNull(PluginUiManifest.parse(plugin(null)));
    }

    @Test
    public void readsTheEntryFirstThenTheFilesInTheirOrder() {
        PluginUiManifest manifest = PluginUiManifest.parse(plugin(
                "{\"id\":\"realistic-cars\",\"api\":1,\"entry\":\"ui/dashboard.js\",\"files\":[\"ui/img/wheel.png\",\"ui/img/b.gif\"]}"));

        assertEquals("realistic-cars", manifest.id);
        assertEquals(1, manifest.api);
        assertEquals("ui/dashboard.js", manifest.entry);
        assertEquals(Arrays.asList("ui/dashboard.js", "ui/img/wheel.png", "ui/img/b.gif"), manifest.files);
    }

    @Test
    public void aFileNamedTwiceTravelsOnce() {
        PluginUiManifest manifest = PluginUiManifest.parse(plugin(
                "{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[\"ui/a.js\",\"ui/b.png\",\"ui/b.png\"]}"));

        assertEquals(Arrays.asList("ui/a.js", "ui/b.png"), manifest.files);
    }

    @Test
    public void theFileListIsOptional() {
        assertEquals(Arrays.asList("ui/a.mjs"), PluginUiManifest.parse(plugin("{\"id\":\"a\",\"api\":2,\"entry\":\"ui/a.mjs\"}")).files);
    }

    @Test
    public void refusesAnIdThatIsNotASlug() {
        refused("{\"id\":\"Cars\",\"api\":1,\"entry\":\"ui/a.js\"}", "ui.id");
        refused("{\"id\":\"-cars\",\"api\":1,\"entry\":\"ui/a.js\"}", "ui.id");
        refused("{\"id\":\"\",\"api\":1,\"entry\":\"ui/a.js\"}", "ui.id");
        refused("{\"api\":1,\"entry\":\"ui/a.js\"}", "ui.id");
    }

    @Test
    public void refusesAMissingOrBrokenApiVersion() {
        refused("{\"id\":\"a\",\"entry\":\"ui/a.js\"}", "ui.api");
        refused("{\"id\":\"a\",\"api\":0,\"entry\":\"ui/a.js\"}", "ui.api");
        refused("{\"id\":\"a\",\"api\":1.5,\"entry\":\"ui/a.js\"}", "ui.api");
        refused("{\"id\":\"a\",\"api\":\"1\",\"entry\":\"ui/a.js\"}", "ui.api");
    }

    @Test
    public void onlyFilesUnderTheUiFolderLeaveTheJar() {
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"dashboard.js\"}", "not a file under ui/");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/../plugin.js\"}", "not a file under ui/");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[\"plugin.json\"]}", "not a file under ui/");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[\"ui/../com/x/Secret.class\"]}", "not a file under ui/");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[\"ui//b.png\"]}", "not a file under ui/");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[\"ui\\\\b.png\"]}", "not a file under ui/");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[\"/ui/b.png\"]}", "not a file under ui/");
    }

    @Test
    public void onlyWebFilesLeaveTheJar() {
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[\"ui/Secret.class\"]}", "not a file type");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[\"ui/readme\"]}", "not a file type");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.png\"}", "ui.entry");
    }

    @Test
    public void refusesShapesThatAreNotTheDeclaredOnes() {
        refused("\"ui/a.js\"", "must be an object");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":\"ui/b.png\"}", "ui.files");
        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[1]}", "ui.files");
    }

    @Test
    public void refusesMoreFilesThanAModuleMayCarry() {
        StringBuilder files = new StringBuilder();

        for (int i = 0; i < PluginUi.MAX_FILES; i++) {
            files.append(i == 0 ? "" : ",").append("\"ui/img/").append(i).append(".png\"");
        }

        refused("{\"id\":\"a\",\"api\":1,\"entry\":\"ui/a.js\",\"files\":[" + files + "]}", "more than");
    }

    @Test
    public void tellsTheBrowserWhatAFileIs() {
        assertEquals("text/javascript", PluginUiManifest.contentType("ui/a.js"));
        assertEquals("image/png", PluginUiManifest.contentType("ui/img/A.PNG"));
        assertNull(PluginUiManifest.contentType("ui/a.b/readme"));
        assertNull(PluginUiManifest.contentType("ui/a.exe"));
    }
}
