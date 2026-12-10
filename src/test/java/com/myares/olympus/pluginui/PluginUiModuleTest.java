package com.myares.olympus.pluginui;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.myares.olympus.PacketReader.readString;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class PluginUiModuleTest {
    private static final String MANIFEST = "{\"main\":\"a.B\",\"name\":\"Cars\",\"author\":\"x\","
            + "\"ui\":{\"id\":\"cars\",\"api\":1,\"entry\":\"ui/dashboard.js\",\"files\":[\"ui/img/wheel.png\"]}}";

    /* What a plugin's main class looks like from here: a public method found by name. */
    public static final class Listener {
        final List<String> received = new ArrayList<>();

        public void olympusUiMessage(Habbo habbo, String text) {
            if ("boom".equals(text)) {
                throw new IllegalStateException("plugin bug");
            }

            received.add(text);
        }
    }

    public static final class Silent {
    }

    private static Map<String, byte[]> jar() {
        Map<String, byte[]> jar = new HashMap<>();
        jar.put("plugin.json", MANIFEST.getBytes(StandardCharsets.UTF_8));
        jar.put("ui/dashboard.js", "export default () => null;".getBytes(StandardCharsets.UTF_8));
        jar.put("ui/img/wheel.png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 0, 1, 2, 3});
        jar.put("ui/secret.js", "never declared".getBytes(StandardCharsets.UTF_8));
        return jar;
    }

    private static PluginUiModule.Source source(Map<String, byte[]> jar) {
        return name -> jar.containsKey(name) ? new ByteArrayInputStream(jar.get(name)) : null;
    }

    private static byte[] content(PluginUiModule.File file) {
        return Base64.getDecoder().decode(String.join("", file.chunks));
    }

    @Test
    public void loadsTheDeclaredFilesAndNothingElse() throws IOException {
        Map<String, byte[]> jar = jar();
        PluginUiModule module = PluginUiModule.load("Cars", new Listener(), source(jar));

        assertEquals("cars", module.id);
        assertEquals(1, module.api);
        assertEquals("ui/dashboard.js", module.entry);
        assertEquals(2, module.files.size());

        assertEquals("ui/dashboard.js", module.files.get(0).name);
        assertEquals("text/javascript", module.files.get(0).contentType);
        assertArrayEquals(jar.get("ui/dashboard.js"), content(module.files.get(0)));

        assertEquals("ui/img/wheel.png", module.files.get(1).name);
        assertEquals("image/png", module.files.get(1).contentType);
        assertEquals(8, module.files.get(1).bytes);
        assertArrayEquals(jar.get("ui/img/wheel.png"), content(module.files.get(1)));
    }

    @Test
    public void aPluginWithoutAnInterfaceLoadsNothing() throws IOException {
        Map<String, byte[]> jar = new HashMap<>();
        jar.put("plugin.json", "{\"main\":\"a.B\",\"name\":\"Plain\",\"author\":\"x\"}".getBytes(StandardCharsets.UTF_8));

        assertNull(PluginUiModule.load("Plain", new Silent(), source(jar)));
        assertNull(PluginUiModule.load("Nothing", new Silent(), source(new HashMap<>())));
    }

    @Test
    public void aDeclaredFileMissingFromTheJarIsRefusedByName() throws IOException {
        Map<String, byte[]> jar = jar();
        jar.remove("ui/img/wheel.png");

        try {
            PluginUiModule.load("Cars", new Listener(), source(jar));
            fail("loaded without the picture");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("ui/img/wheel.png"));
        }
    }

    @Test
    public void aFileAboveTheLimitIsRefused() throws IOException {
        Map<String, byte[]> jar = jar();
        jar.put("ui/img/wheel.png", new byte[PluginUi.MAX_FILE_BYTES + 1]);

        try {
            PluginUiModule.load("Cars", new Listener(), source(jar));
            fail("loaded an oversized picture");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("weighs more"));
        }
    }

    @Test
    public void aLargeFileTravelsInPiecesAPacketStringCanHold() {
        byte[] content = new byte[100000];

        for (int i = 0; i < content.length; i++) {
            content[i] = (byte) (i * 31);
        }

        List<String> chunks = PluginUiModule.chunks(content);

        assertTrue(chunks.size() > 1);
        for (String chunk : chunks) {
            assertTrue(chunk.getBytes(StandardCharsets.UTF_8).length <= 65535);
        }
        assertArrayEquals(content, Base64.getDecoder().decode(String.join("", chunks)));
        assertTrue(PluginUiModule.chunks(new byte[0]).isEmpty());
    }

    @Test
    public void handsAMessageToThePluginAndSurvivesAPluginThatThrows() throws IOException {
        Listener listener = new Listener();
        PluginUiModule module = PluginUiModule.load("Cars", listener, source(jar()));

        assertTrue(module.listens());
        module.deliver(null, "{\"t\":\"hello\"}");
        module.deliver(null, "boom");
        module.deliver(null, "after");

        assertEquals(Arrays.asList("{\"t\":\"hello\"}", "after"), listener.received);
    }

    @Test
    public void aPluginWithoutTheMethodOnlyShows() throws IOException {
        PluginUiModule module = PluginUiModule.load("Cars", new Silent(), source(jar()));

        assertFalse(module.listens());
        module.deliver(null, "dropped");
    }

    @Test
    public void twoPluginsClaimingOneIdTheFirstByNameKeepsIt() throws IOException {
        PluginUiModule b = PluginUiModule.load("B plugin", new Silent(), source(jar()));
        PluginUiModule a = PluginUiModule.load("A plugin", new Silent(), source(jar()));

        Map<String, PluginUiModule> modules = PluginUiRegistry.index(Arrays.asList(b, a));

        assertEquals(1, modules.size());
        assertEquals("A plugin", modules.get("cars").pluginName);
    }

    @Test
    public void writesAFileInTheOrderTheClientReads() throws IOException {
        PluginUiModule module = PluginUiModule.load("Cars", new Listener(), source(jar()));
        ServerMessage message = new ServerMessage(PluginUi.FILE);
        PluginUiFileComposer.write(message, module.id, module.files.get(1));

        ByteBuf buf = message.get();
        try {
            assertEquals(buf.readableBytes() - 4, buf.readInt());
            assertEquals(PluginUi.FILE, buf.readShort());
            assertEquals("cars", readString(buf));
            assertEquals("ui/img/wheel.png", readString(buf));
            assertEquals("image/png", readString(buf));
            assertEquals(1, buf.readInt());
            assertArrayEquals(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0, 1, 2, 3}, Base64.getDecoder().decode(readString(buf)));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void writesTheModuleListInTheOrderTheClientReads() throws IOException {
        PluginUiModule module = PluginUiModule.load("Cars", new Listener(), source(jar()));
        ServerMessage message = new ServerMessage(PluginUi.MODULES);
        PluginUiModulesComposer.write(message, Arrays.asList(module));

        ByteBuf buf = message.get();
        try {
            assertEquals(buf.readableBytes() - 4, buf.readInt());
            assertEquals(PluginUi.MODULES, buf.readShort());
            assertEquals(1, buf.readInt());
            assertEquals("cars", readString(buf));
            assertEquals(1, buf.readInt());
            assertEquals("ui/dashboard.js", readString(buf));
            assertEquals(2, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }
}
