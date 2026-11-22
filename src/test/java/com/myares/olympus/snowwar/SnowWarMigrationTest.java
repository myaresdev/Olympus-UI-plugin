package com.myares.olympus.snowwar;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SnowWarMigrationTest {
    private static final Path SOURCES = Paths.get("src/main/java/com/myares/olympus/snowwar");
    private static final Pattern SETTING = Pattern.compile("\"((?:gamecenter|hotel)\\.[a-z0-9_.]+)\"");

    @Test
    public void theBundledArenaModelIsStoredTheWayRoomModelsKeepsIt() throws IOException {
        String heightmap = SnowWarMigration.readResource("model_arena_1_heightmap.txt");
        String[] rows = heightmap.split("\r\n");

        assertEquals(50, rows.length);
        for (String row : rows) assertEquals(row, 50, row.length());
        assertFalse(heightmap.endsWith("\r\n"));

        String items = SnowWarMigration.readResource("model_arena_1_items.txt");
        assertTrue(items.contains("\r\nsnowball_machine "));
        assertTrue(items.contains("\r\nspawn "));
        assertFalse(items.replace("\r\n", "").contains("\n"));
    }

    /* A setting the engine reads but the migration never adds is logged as missing on every read. */
    @Test
    public void everySettingTheEngineReadsIsSeeded() throws IOException {
        Set<String> seeded = new HashSet<>();
        for (String[] setting : SnowWarMigration.SETTINGS) assertTrue(setting[0], seeded.add(setting[0]));

        Set<String> missing = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : (Iterable<Path>) files.filter(path -> path.toString().endsWith(".java"))::iterator) {
                if (file.getFileName().toString().equals("SnowWarMigration.java")) continue;

                Matcher matcher = SETTING.matcher(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
                while (matcher.find()) {
                    String key = matcher.group(1);
                    // Per-arena overrides: only arena 1 has a model row of its own.
                    if (key.equals("gamecenter.snowwar.map.model.")) key += "1";
                    if (!seeded.contains(key)) missing.add(key);
                }
            }
        }

        assertTrue("settings read but never seeded: " + missing, missing.isEmpty());
    }

    @Test
    public void theSaveCommandTextsAreSeeded() {
        Set<String> texts = new HashSet<>();
        for (String[] text : SnowWarMigration.TEXTS) texts.add(text[0]);

        assertTrue(texts.contains("commands.keys.cmd_snowwar_save"));
        assertTrue(texts.contains("commands.success.cmd_snowwar_save"));
        assertTrue(texts.contains("commands.error.cmd_snowwar_save.wrong_room"));
        assertTrue(texts.contains("commands.error.cmd_snowwar_save.no_model"));
    }
}
