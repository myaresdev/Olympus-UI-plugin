package com.myares.olympus.ui;

import com.myares.olympus.badges.BadgeAdmin;

import java.io.File;
import java.sql.SQLException;

/**
 * The game assets as a folder on the emulator's machine. The client only ever needs their URL;
 * saving a badge uploaded from the game needs the folder itself, and the emulator cannot work that
 * out from the URL. Every Nitro asset pack keeps the badges in the same place below it.
 */
final class AssetsFolder {
    static final String BADGES_PATH = "c_images/album1584";

    static final String NOT_FOUND = "folder_not_found";
    static final String BADGES_UNUSABLE = "badge_folder_unusable";

    /** The emulator setting that holds the badge folder. */
    interface BadgeSetting {
        String current();

        void store(String directory) throws SQLException;
    }

    private AssetsFolder() {
    }

    static String badges(String assetsDir) {
        return slashes(new File(assetsDir.trim(), BADGES_PATH).getAbsolutePath());
    }

    /** Error code, or {@code null} when badges can be written below this folder. */
    static String problem(String assetsDir) {
        String folder = assetsDir == null ? "" : assetsDir.trim();
        if (folder.isEmpty() || !new File(folder).isDirectory()) {
            return NOT_FOUND;
        }
        return BadgeAdmin.isUsableDirectory(badges(folder)) ? null : BADGES_UNUSABLE;
    }

    /** The assets folder a badge folder belongs to, or {@code null} when it does not follow the stock layout. */
    static String of(String badgeDir) {
        String folder = slashes(badgeDir == null ? "" : badgeDir.trim()).replaceAll("/+$", "");
        String suffix = "/" + BADGES_PATH;
        return folder.length() > suffix.length() && folder.endsWith(suffix) ? folder.substring(0, folder.length() - suffix.length()) : null;
    }

    private static String slashes(String path) {
        return path.replace('\\', '/');
    }
}
