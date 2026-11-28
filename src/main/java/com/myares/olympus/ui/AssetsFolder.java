package com.myares.olympus.ui;

import com.eu.habbo.Emulator;
import com.myares.olympus.badges.BadgeAdmin;
import com.myares.olympus.custombadges.CustomBadges;

import java.io.File;

/**
 * The game assets as a folder on the emulator's machine. The client only ever needs their URL;
 * saving a badge uploaded from the game needs the folder itself, and the emulator cannot work that
 * out from the URL. Every Nitro asset pack keeps the badges in the same place below it.
 */
public final class AssetsFolder {
    static final String BADGES_PATH = "c_images/album1584";
    static final String BADGES_KEY = CustomBadges.CONFIG_DIR;

    static final String BADGES_UNUSABLE = "badge_folder_unusable";

    private AssetsFolder() {
    }

    static String badges(String assetsDir) {
        return FolderPaths.slashes(new File(assetsDir.trim(), BADGES_PATH).getAbsolutePath());
    }

    /** Error code, or {@code null} when badges can be written below this folder. */
    static String problem(String assetsDir) {
        String folder = assetsDir == null ? "" : assetsDir.trim();
        if (folder.isEmpty() || !new File(folder).isDirectory()) {
            return FolderPaths.NOT_FOUND;
        }
        return BadgeAdmin.isUsableDirectory(badges(folder)) ? null : BADGES_UNUSABLE;
    }

    /** The assets folder of this hotel: the one the plugin serves, else the one its badge folder sits in; {@code null} when neither is set. */
    public static String current() {
        return current(Emulator.getConfig().getValue(UiSettings.ASSETS_DIR_KEY, UiSettings.DEFAULT_ASSETS_DIR), CustomBadges.directory());
    }

    static String current(String servedDir, String badgeDir) {
        String served = servedDir == null ? "" : servedDir.trim();
        return served.isEmpty() ? of(badgeDir) : FolderPaths.slashes(new File(served).getAbsolutePath());
    }

    /** The assets folder a badge folder belongs to, or {@code null} when it does not follow the stock layout. */
    static String of(String badgeDir) {
        return FolderPaths.parentOf(badgeDir, "/" + BADGES_PATH);
    }
}
