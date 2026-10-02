package com.myares.olympus.camera;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * A camera photo is stored the way the CMS and the photo furniture already
 * expect from the external camera server: {@code <userId>_<timestamp>.png}
 * plus a half-size {@code _small.png} in the folder served at camera.url.
 * The client's PNG is written untouched; decoding it only validates it.
 */
public final class RoomPictureFile {
    public static final int MAX_DIMENSION = 1024;

    private RoomPictureFile() {
    }

    public static String baseName(int userId, int timestamp) {
        return userId + "_" + timestamp;
    }

    public static BufferedImage decode(byte[] png) throws IOException {
        if (!RoomThumbnailFile.isPng(png)) throw new IOException("not a PNG (" + (png == null ? 0 : png.length) + " bytes)");

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));

        if (image == null) throw new IOException("PNG could not be decoded");
        if (image.getWidth() > MAX_DIMENSION || image.getHeight() > MAX_DIMENSION) {
            throw new IOException("PNG too large: " + image.getWidth() + "x" + image.getHeight());
        }

        return image;
    }

    public static BufferedImage halfSize(BufferedImage image) {
        int width = Math.max(1, image.getWidth() / 2);
        int height = Math.max(1, image.getHeight() / 2);
        BufferedImage small = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = small.createGraphics();

        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            graphics.drawImage(image, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }

        return small;
    }

    /** Writes both files and returns the file name of the full-size photo. */
    public static String write(String outputDirectory, int userId, int timestamp, byte[] png) throws IOException {
        if (userId <= 0) throw new IOException("invalid user id " + userId);

        BufferedImage image = decode(png);
        String baseName = baseName(userId, timestamp);
        Path directory = Paths.get(outputDirectory);
        Files.createDirectories(directory);
        Files.write(directory.resolve(baseName + ".png"), png);

        if (!ImageIO.write(halfSize(image), "png", directory.resolve(baseName + "_small.png").toFile())) {
            throw new IOException("no PNG writer available");
        }

        return baseName + ".png";
    }
}
