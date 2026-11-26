package com.myares.olympus.ui;

/** What the setup's folder answers have in common. */
final class FolderPaths {
    static final String NOT_FOUND = "folder_not_found";

    private FolderPaths() {
    }

    static String slashes(String path) {
        return path.replace('\\', '/');
    }

    /** The folder that holds {@code dir} at {@code suffix}, or {@code null} when {@code dir} does not end with it. */
    static String parentOf(String dir, String suffix) {
        String folder = slashes(dir == null ? "" : dir.trim()).replaceAll("/+$", "");
        return folder.length() > suffix.length() && folder.endsWith(suffix) ? folder.substring(0, folder.length() - suffix.length()) : null;
    }
}
