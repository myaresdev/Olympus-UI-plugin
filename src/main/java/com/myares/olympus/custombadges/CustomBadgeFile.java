package com.myares.olympus.custombadges;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A custom badge is a 40x40 PNG drawn in the client and stored as an indexed
 * GIF next to the stock badges, so {@code badge.asset.url} resolves it like
 * any other code. Alpha below 128 becomes the GIF's transparent index.
 */
public final class CustomBadgeFile {
    public static final int WIDTH = 40;
    public static final int HEIGHT = 40;
    public static final int MAX_BYTES = 40960;

    private static final byte[] PNG_MAGIC = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    private CustomBadgeFile() {
    }

    /** What is wrong with the length an upload announces, before its bytes are read; {@code null} when it can be read. */
    public static CustomBadgeException lengthProblem(int length, int available) {
        if (length > MAX_BYTES) return new CustomBadgeException("too_large", "Badge image exceeds " + MAX_BYTES + " bytes.");
        if (length <= 0 || length > available) return new CustomBadgeException("invalid_image", "Badge image is empty or arrived incomplete.");
        return null;
    }

    public static BufferedImage decode(byte[] png) throws CustomBadgeException {
        if (png == null || png.length == 0) throw new CustomBadgeException("empty", "Badge image is empty.");
        if (png.length > MAX_BYTES) throw new CustomBadgeException("too_large", "Badge image exceeds " + MAX_BYTES + " bytes.");
        if (png.length < PNG_MAGIC.length) throw new CustomBadgeException("invalid_image", "Badge image must be a PNG.");

        for (int i = 0; i < PNG_MAGIC.length; i++) {
            if (png[i] != PNG_MAGIC[i]) throw new CustomBadgeException("invalid_image", "Badge image must be a PNG.");
        }

        BufferedImage image;

        try {
            image = ImageIO.read(new ByteArrayInputStream(png));
        } catch (IOException e) {
            throw new CustomBadgeException("invalid_image", "Badge image could not be decoded.");
        }

        if (image == null) throw new CustomBadgeException("invalid_image", "Badge image could not be decoded.");
        if (image.getWidth() != WIDTH || image.getHeight() != HEIGHT) {
            throw new CustomBadgeException("wrong_dimensions", "Badge image must be " + WIDTH + "x" + HEIGHT + " pixels.");
        }

        return image;
    }

    public static Path write(String directory, String badgeId, BufferedImage image) throws IOException {
        if (directory == null || directory.isEmpty()) throw new IOException("badge directory not configured");

        Path dir = Paths.get(directory).toAbsolutePath();
        Files.createDirectories(dir);
        Path target = dir.resolve(badgeId + ".gif");

        if (!ImageIO.write(toIndexedGif(image), "gif", target.toFile())) throw new IOException("no GIF writer available");

        return target;
    }

    public static void delete(String directory, String badgeId) {
        if (directory == null || directory.isEmpty()) return;

        try {
            Files.deleteIfExists(Paths.get(directory).resolve(badgeId + ".gif"));
        } catch (IOException ignored) {
        }
    }

    static BufferedImage toIndexedGif(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);

        Map<Integer, Integer> indexByColor = new LinkedHashMap<Integer, Integer>();
        indexByColor.put(0, 0);

        for (int pixel : pixels) {
            int key = paletteKey(pixel);
            if (key == 0 || indexByColor.size() >= 256) continue;
            if (!indexByColor.containsKey(key)) indexByColor.put(key, indexByColor.size());
        }

        int count = indexByColor.size();
        byte[] r = new byte[count];
        byte[] g = new byte[count];
        byte[] b = new byte[count];
        int i = 0;

        for (Integer color : indexByColor.keySet()) {
            r[i] = (byte) ((color >>> 16) & 0xff);
            g[i] = (byte) ((color >>> 8) & 0xff);
            b[i] = (byte) (color & 0xff);
            i++;
        }

        IndexColorModel colorModel = new IndexColorModel(8, count, r, g, b, 0);
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_INDEXED, colorModel);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Integer index = indexByColor.get(paletteKey(pixels[y * width + x]));
                out.getRaster().setSample(x, y, 0, index == null ? 0 : index);
            }
        }

        return out;
    }

    private static int paletteKey(int argb) {
        return ((argb >>> 24) & 0xff) < 128 ? 0 : (argb | 0xFF000000);
    }
}
