package com.myares.olympus.ui;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Maps URL paths onto one directory. Every lookup stays inside the root: the path is
 * normalised first and anything that escapes resolves to null.
 */
final class StaticFiles {
    private static final Map<String, String> MIME_TYPES = new HashMap<>();
    private static final String DEFAULT_MIME = "application/octet-stream";

    static {
        MIME_TYPES.put("html", "text/html; charset=utf-8");
        MIME_TYPES.put("htm", "text/html; charset=utf-8");
        MIME_TYPES.put("js", "application/javascript; charset=utf-8");
        MIME_TYPES.put("mjs", "application/javascript; charset=utf-8");
        MIME_TYPES.put("css", "text/css; charset=utf-8");
        MIME_TYPES.put("json", "application/json; charset=utf-8");
        MIME_TYPES.put("jsonc", "application/json; charset=utf-8");
        MIME_TYPES.put("map", "application/json; charset=utf-8");
        MIME_TYPES.put("txt", "text/plain; charset=utf-8");
        MIME_TYPES.put("xml", "application/xml; charset=utf-8");
        MIME_TYPES.put("svg", "image/svg+xml");
        MIME_TYPES.put("png", "image/png");
        MIME_TYPES.put("gif", "image/gif");
        MIME_TYPES.put("jpg", "image/jpeg");
        MIME_TYPES.put("jpeg", "image/jpeg");
        MIME_TYPES.put("webp", "image/webp");
        MIME_TYPES.put("ico", "image/x-icon");
        MIME_TYPES.put("mp3", "audio/mpeg");
        MIME_TYPES.put("ogg", "audio/ogg");
        MIME_TYPES.put("wav", "audio/wav");
        MIME_TYPES.put("webm", "video/webm");
        MIME_TYPES.put("mp4", "video/mp4");
        MIME_TYPES.put("woff", "font/woff");
        MIME_TYPES.put("woff2", "font/woff2");
        MIME_TYPES.put("ttf", "font/ttf");
        MIME_TYPES.put("otf", "font/otf");
        MIME_TYPES.put("wasm", "application/wasm");
        MIME_TYPES.put("webmanifest", "application/manifest+json");
        MIME_TYPES.put("nitro", DEFAULT_MIME);
    }

    private final Path root;

    StaticFiles(File root) {
        this.root = root.toPath().toAbsolutePath().normalize();
    }

    File root() {
        return root.toFile();
    }

    boolean exists() {
        return Files.isDirectory(root);
    }

    /**
     * Regular file for a decoded URL path, or null when the path is empty, escapes the root,
     * or does not point to a regular file. A trailing slash means {@code index.html} in that folder.
     */
    File resolve(String urlPath) {
        if (urlPath == null) {
            return null;
        }
        String relative = urlPath.startsWith("/") ? urlPath.substring(1) : urlPath;
        if (relative.isEmpty() || relative.endsWith("/")) {
            relative += "index.html";
        }
        if (relative.indexOf('\0') >= 0 || relative.indexOf('\\') >= 0) {
            return null;
        }

        Path target = root.resolve(relative).normalize();
        if (!target.startsWith(root) || target.equals(root)) {
            return null;
        }
        return Files.isRegularFile(target) ? target.toFile() : null;
    }

    static String contentType(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return DEFAULT_MIME;
        }
        String type = MIME_TYPES.get(fileName.substring(dot + 1).toLowerCase(Locale.ROOT));
        return type == null ? DEFAULT_MIME : type;
    }

    static byte[] read(File file) throws IOException {
        return Files.readAllBytes(file.toPath());
    }
}
