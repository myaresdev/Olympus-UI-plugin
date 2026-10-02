package com.myares.olympus.camera;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * The room thumbnail the Nitro client sends is a ready PNG (110x110), not the
 * scene JSON the stock camera server expects. Storing it is a file write into
 * the folder the CMS already serves at thumbnails.url.
 */
public final class RoomThumbnailFile {
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    private RoomThumbnailFile() {
    }

    public static boolean isPng(byte[] data) {
        if (data == null || data.length <= PNG_MAGIC.length || data.length > MAX_BYTES) return false;

        for (int i = 0; i < PNG_MAGIC.length; i++) {
            if (data[i] != PNG_MAGIC[i]) return false;
        }

        return true;
    }

    public static Path pathFor(String outputDirectory, int roomId) {
        return Paths.get(outputDirectory).resolve(roomId + ".png");
    }

    public static Path write(String outputDirectory, int roomId, byte[] png) throws IOException {
        if (!isPng(png)) throw new IOException("not a PNG (" + (png == null ? 0 : png.length) + " bytes)");
        if (roomId <= 0) throw new IOException("invalid room id " + roomId);

        Path target = pathFor(outputDirectory, roomId);
        Files.createDirectories(target.getParent());
        Files.write(target, png);

        return target;
    }
}
