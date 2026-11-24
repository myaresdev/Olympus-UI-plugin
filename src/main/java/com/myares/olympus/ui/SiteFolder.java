package com.myares.olympus.ui;

import com.myares.olympus.badges.BadgeAdmin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The website's public folder on the emulator's machine. Photos, room thumbnails, voice messages and
 * group badges are written below its {@code usercontent/}; a stock database points those settings at
 * the server the database was exported from.
 */
final class SiteFolder {
    static final String BADGE_PARTS_DIR_KEY = "imager.location.badgeparts";
    static final String GROUP_BADGES_DIR_KEY = "imager.location.output.badges";
    static final String VOICE_URL_KEY = "voice.url";

    static final String UNWRITABLE = "usercontent_unwritable";

    private static final String USERCONTENT = "usercontent";
    private static final String CAMERA = "/camera";
    private static final String[] FOLDERS = {"camera/thumbnail", "voice", "badgeparts/generated"};

    private SiteFolder() {
    }

    /** Every emulator setting that follows from the folder; the trailing slashes match the stock rows. */
    static Map<String, String> settings(String siteDir, String cameraUrl, String voiceUrl) {
        String usercontent = usercontent(siteDir);
        Map<String, String> values = new LinkedHashMap<>();
        values.put(UiSettings.CAMERA_DIR_KEY, usercontent + CAMERA + "/");
        values.put(UiSettings.THUMBNAIL_DIR_KEY, usercontent + CAMERA + "/thumbnail/");
        values.put(UiSettings.VOICE_DIR_KEY, usercontent + "/voice/");
        values.put(BADGE_PARTS_DIR_KEY, usercontent + "/badgeparts");
        values.put(GROUP_BADGES_DIR_KEY, usercontent + "/badgeparts/generated/");
        values.put(UiSettings.CAMERA_URL_KEY, cameraUrl);
        values.put(VOICE_URL_KEY, voiceUrl);
        return values;
    }

    /** Error code, or {@code null} when user content can be written below this folder. */
    static String problem(String siteDir) {
        String folder = siteDir == null ? "" : siteDir.trim();
        File site = new File(folder);
        if (folder.isEmpty() || !site.isDirectory()) {
            return AssetsFolder.NOT_FOUND;
        }
        File usercontent = new File(site, USERCONTENT);
        return BadgeAdmin.isUsableDirectory((usercontent.exists() ? usercontent : site).getPath()) ? null : UNWRITABLE;
    }

    static void prepare(String siteDir) throws IOException {
        for (String folder : FOLDERS) {
            Files.createDirectories(new File(usercontent(siteDir), folder).toPath());
        }
    }

    /** The site folder a photo folder belongs to, or {@code null} when it does not follow the stock layout. */
    static String of(String cameraDir) {
        String folder = slashes(cameraDir == null ? "" : cameraDir.trim()).replaceAll("/+$", "");
        String suffix = "/" + USERCONTENT + CAMERA;
        return folder.length() > suffix.length() && folder.endsWith(suffix) ? folder.substring(0, folder.length() - suffix.length()) : null;
    }

    private static String usercontent(String siteDir) {
        return slashes(new File(siteDir.trim(), USERCONTENT).getAbsolutePath());
    }

    private static String slashes(String path) {
        return path.replace('\\', '/');
    }
}
