package com.myares.olympus.ui;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNull;

public class StaticFilesTest {
    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    private StaticFiles filesWith(String... relativePaths) throws IOException {
        File root = temp.newFolder("ui");
        for (String relative : relativePaths) {
            File file = new File(root, relative);
            Files.createDirectories(file.getParentFile().toPath());
            Files.write(file.toPath(), "x".getBytes(StandardCharsets.UTF_8));
        }
        return new StaticFiles(root);
    }

    @Test
    public void resolvesFilesInsideTheRootAndIndexForFolders() throws IOException {
        StaticFiles files = filesWith("index.html", "assets/app.js");

        assertEquals("index.html", files.resolve("/").getName());
        assertEquals("index.html", files.resolve("").getName());
        assertEquals("app.js", files.resolve("/assets/app.js").getName());
        assertNull(files.resolve("/assets/missing.js"));
        assertNull(files.resolve("/assets"));
    }

    @Test
    public void refusesEverythingThatEscapesTheRoot() throws IOException {
        StaticFiles files = filesWith("index.html");
        File secret = new File(files.root().getParentFile(), "secret.txt");
        Files.write(secret.toPath(), "s".getBytes(StandardCharsets.UTF_8));

        assertTrue(secret.isFile());
        assertNull(files.resolve("/../secret.txt"));
        assertNull(files.resolve("/assets/../../secret.txt"));
        assertNull(files.resolve("/..\\secret.txt"));
        assertNull(files.resolve("/index.html\0"));
        assertNull(files.resolve(null));
    }

    @Test
    public void contentTypeFollowsTheExtension() {
        assertEquals("text/html; charset=utf-8", StaticFiles.contentType("index.html"));
        assertEquals("application/javascript; charset=utf-8", StaticFiles.contentType("app-1a2b.JS"));
        assertEquals("application/json; charset=utf-8", StaticFiles.contentType("FurnitureData.json"));
        assertEquals("image/png", StaticFiles.contentType("1_1700000000.png"));
        assertEquals("font/woff2", StaticFiles.contentType("ubuntu.woff2"));
        assertEquals("application/octet-stream", StaticFiles.contentType("throne.nitro"));
        assertEquals("application/octet-stream", StaticFiles.contentType("README"));
        assertEquals("application/octet-stream", StaticFiles.contentType("trailing."));
    }
}
