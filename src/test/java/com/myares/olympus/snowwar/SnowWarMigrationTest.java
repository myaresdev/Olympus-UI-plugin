package com.myares.olympus.snowwar;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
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
    private static final Pattern NUMERIC_DEFAULT = Pattern.compile("\"(gamecenter\\.[a-z0-9_.]+)\"\\s*,\\s*(\\d+)\\)");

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

    /* A read that names its key instead of going through SnowWarSetting is logged as missing on every read: the migration seeds only those. */
    @Test
    public void everySettingTheEngineReadsIsSeeded() throws IOException {
        Set<String> seeded = new HashSet<>();
        for (SnowWarSetting setting : SnowWarSetting.values()) assertTrue(setting.key, seeded.add(setting.key));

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

    /* The default in code only shows while the row is missing: it has to be the value the migration seeds. */
    @Test
    public void theDefaultsInCodeAreTheSeededValues() throws IOException {
        Map<String, String> seeded = new HashMap<>();
        for (SnowWarSetting setting : SnowWarSetting.values()) seeded.put(setting.key, setting.seed);

        Set<String> different = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : (Iterable<Path>) files.filter(path -> path.toString().endsWith(".java"))::iterator) {
                Matcher matcher = NUMERIC_DEFAULT.matcher(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
                while (matcher.find()) {
                    if (!matcher.group(2).equals(seeded.get(matcher.group(1)))) different.add(matcher.group(1) + " = " + matcher.group(2));
                }
            }
        }

        assertTrue("defaults in code that differ from the seed: " + different, different.isEmpty());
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
