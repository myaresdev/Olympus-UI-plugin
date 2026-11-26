package com.myares.olympus.settings;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TunableDefaultsTest {
    private static final Path SOURCES = Paths.get("src/main/java/com/myares/olympus");
    private static final Pattern READ = Pattern.compile(
            "(?<!getTexts\\(\\)\\.)(?:getInt|getValue|aliases)\\(\\s*\"((?:olympus|mentions|voice)\\.[a-z0-9_.]+)\"\\s*,\\s*(\\d+|\"[^\"]*\")");
    private static final Pattern TEXT_READ = Pattern.compile("getTexts\\(\\)\\.getValue\\(\\s*\"([a-z0-9_.]+)\"\\s*,\\s*\"([^\"]+)\"");
    private static final Pattern RARITY = Pattern.compile("maxOwners\\(\"([a-z]+)\", (\\d+)\\)");
    private static final Pattern STOCK_REGISTER = Pattern.compile("getConfig\\(\\)\\s*\\.register\\(");

    private static Map<String, String> seeded(String[][] rows) {
        Map<String, String> seeded = new HashMap<>();
        for (String[] row : rows) assertNull(row[0], seeded.put(row[0], row[1]));
        return seeded;
    }

    private static Iterable<Path> sources(Stream<Path> files) {
        return files.filter(path -> path.toString().endsWith(".java"))::iterator;
    }

    /* A key the table does not have is logged as missing on every read, and a hotel cannot find it to change it. */
    @Test
    public void everyTunableReadWithADefaultInCodeIsSeededWithThatDefault() throws IOException {
        Map<String, String> seeded = seeded(TunableDefaults.DEFAULTS);
        Map<String, String> texts = seeded(TunableDefaults.TEXTS);
        Set<String> wrong = new TreeSet<>();

        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : sources(files)) {
                String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);

                Matcher read = READ.matcher(source);
                while (read.find()) {
                    String fallback = read.group(2).replace("\"", "");
                    if (!fallback.equals(seeded.get(read.group(1)))) wrong.add(read.group(1) + " = " + fallback);
                }

                Matcher text = TEXT_READ.matcher(source);
                while (text.find()) {
                    if (!text.group(2).equals(texts.get(text.group(1)))) wrong.add(text.group(1) + " = " + text.group(2));
                }

                Matcher rarity = RARITY.matcher(source);
                while (rarity.find()) {
                    String key = "olympus.badge_leaderboard.rarity." + rarity.group(1) + "_max_owners";
                    if (!rarity.group(2).equals(seeded.get(key))) wrong.add(key + " = " + rarity.group(2));
                }
            }
        }

        assertTrue("read with a default the seed does not carry: " + wrong, wrong.isEmpty());
    }

    /* The stock register inserts without a column list and fails where emulator_settings has more columns. */
    @Test
    public void noSettingIsSeededThroughTheStockRegister() throws IOException {
        Set<String> offenders = new TreeSet<>();

        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : sources(files)) {
                String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                if (STOCK_REGISTER.matcher(source).find()) offenders.add(file.getFileName().toString());
            }
        }

        assertTrue("seeded with ConfigurationManager.register: " + offenders, offenders.isEmpty());
    }
}
