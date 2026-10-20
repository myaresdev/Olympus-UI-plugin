package com.myares.olympus.ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * The saved {@code renderer-config.json} / {@code ui-config.json} under {@code ui/configuration}.
 * Until both exist the UI is served a proposal built from the templates and {@link DiscoveredDefaults}.
 */
final class SetupStore {
    static final String SETUP_FILE = "setup.json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Path directory;

    SetupStore(File configurationDirectory) {
        this.directory = configurationDirectory.toPath().toAbsolutePath().normalize();
    }

    File directory() {
        return directory.toFile();
    }

    boolean isCompleted() {
        return Files.isRegularFile(directory.resolve(ConfigTemplates.RENDERER))
                && Files.isRegularFile(directory.resolve(ConfigTemplates.UI));
    }

    /** True when the files can be created or replaced; the UI offers a download otherwise. */
    boolean isWritable() {
        Path probe = directory;
        while (probe != null && !Files.exists(probe)) {
            probe = probe.getParent();
        }
        return probe != null && Files.isWritable(probe);
    }

    /** Saved file as JSON, or null when absent or unreadable. */
    JsonObject read(String name) {
        Path file = directory.resolve(name);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException | JsonParseException | IllegalStateException e) {
            return null;
        }
    }

    void save(JsonObject renderer, JsonObject ui, DiscoveredDefaults discovered) throws IOException {
        Files.createDirectories(directory);
        write(ConfigTemplates.RENDERER, ConfigTemplates.markCompleted(renderer, true));
        write(ConfigTemplates.UI, ConfigTemplates.markCompleted(ui, true));

        JsonObject setup = new JsonObject();
        setup.addProperty("completed", true);
        setup.addProperty("savedAt", System.currentTimeMillis() / 1000L);
        setup.addProperty("base.url", discovered.baseUrl());
        write(SETUP_FILE, setup);
    }

    void reset() throws IOException {
        Files.deleteIfExists(directory.resolve(ConfigTemplates.RENDERER));
        Files.deleteIfExists(directory.resolve(ConfigTemplates.UI));
        Files.deleteIfExists(directory.resolve(SETUP_FILE));
    }

    static String toJson(JsonObject json) {
        return GSON.toJson(json);
    }

    /* Write-then-move: a crash halfway never leaves the UI with a truncated config. */
    private void write(String name, JsonObject json) throws IOException {
        Path target = directory.resolve(name);
        Path temp = directory.resolve(name + ".tmp");
        Files.write(temp, (toJson(json) + "\n").getBytes(StandardCharsets.UTF_8));
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
