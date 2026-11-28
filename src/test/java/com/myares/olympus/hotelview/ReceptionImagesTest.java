package com.myares.olympus.hotelview;

import com.myares.olympus.custombadges.CustomBadgeException;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ReceptionImagesTest {
    private static final int USER = 7;

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    private final Map<Integer, ReceptionImages.Upload> uploads = new HashMap<>();

    private static byte[] image(String format, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, "png".equals(format) ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xFFFF0000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, format, out));
        return out.toByteArray();
    }

    private String folder() {
        return this.temp.getRoot().getAbsolutePath();
    }

    private int send(String name, byte[] file, int offset, int length) throws CustomBadgeException {
        return ReceptionImages.receive(folder(), this.uploads, USER, name, file.length, offset, Arrays.copyOfRange(file, offset, offset + length), 1_000L);
    }

    private void refused(String code, String name, int total, int offset, byte[] chunk) {
        try {
            ReceptionImages.receive(folder(), this.uploads, USER, name, total, offset, chunk, 1_000L);
            fail("expected " + code);
        } catch (CustomBadgeException e) {
            assertEquals(code, e.getCode());
        }
    }

    @Test
    public void anUploadNameIsOnePlainImageFileName() {
        assertTrue(ReceptionImages.isValidUploadName("night-sky_2.png"));
        assertTrue(ReceptionImages.isValidUploadName("a.JPEG"));
        assertTrue(ReceptionImages.isValidUploadName("drape.webp"));

        assertFalse(ReceptionImages.isValidUploadName(null));
        assertFalse(ReceptionImages.isValidUploadName(".png"));
        assertFalse(ReceptionImages.isValidUploadName("../drape.png"));
        assertFalse(ReceptionImages.isValidUploadName("sub/drape.png"));
        assertFalse(ReceptionImages.isValidUploadName("with space.png"));
        assertFalse(ReceptionImages.isValidUploadName("shell.php"));
        assertFalse(ReceptionImages.isValidUploadName("drape.png.php"));
        assertFalse(ReceptionImages.isValidUploadName("vector.svg"));
        assertFalse(ReceptionImages.isValidUploadName("a23456789012345678901234567890123456789012345678x.png"));
    }

    @Test
    public void theListHoldsTheImageFilesOfTheFolderInNameOrder() throws IOException {
        this.temp.newFile("it.png");
        this.temp.newFile("Drape.PNG");
        this.temp.newFile("Terrazza d\u2019ingresso.png");
        this.temp.newFile("notes.txt");
        this.temp.newFile("manifest.json");
        this.temp.newFolder("backup.png");

        assertEquals(Arrays.asList("Drape.PNG", "it.png", "Terrazza d\u2019ingresso.png"), ReceptionImages.list(folder()));
        assertTrue(ReceptionImages.list("").isEmpty());
        assertTrue(ReceptionImages.list(folder() + "/missing").isEmpty());
    }

    @Test
    public void chunksAreAssembledIntoTheFileOnceTheLastOneArrives() throws Exception {
        byte[] file = image("png", 64, 48);
        int half = file.length / 2;
        Path target = this.temp.getRoot().toPath().resolve("night.png");

        assertEquals(half, send("night.png", file, 0, half));
        assertFalse(Files.exists(target));

        assertEquals(file.length, send("night.png", file, half, file.length - half));
        assertArrayEquals(file, Files.readAllBytes(target));
        assertTrue(this.uploads.isEmpty());
    }

    @Test
    public void anExistingImageIsNeverReplaced() throws Exception {
        byte[] stock = "stock".getBytes(StandardCharsets.UTF_8);
        Path target = this.temp.newFile("Drape.png").toPath();
        Files.write(target, stock);

        byte[] file = image("png", 8, 8);
        refused("name_taken", "drape.png", file.length, 0, file);

        assertArrayEquals(stock, Files.readAllBytes(target));
        assertTrue(this.uploads.isEmpty());
    }

    @Test
    public void aChunkOutOfOrderEndsTheUpload() throws Exception {
        byte[] file = image("png", 64, 48);

        refused("upload_interrupted", "night.png", file.length, 10, Arrays.copyOfRange(file, 10, 20));

        send("night.png", file, 0, 10);
        refused("upload_interrupted", "night.png", file.length, 30, Arrays.copyOfRange(file, 30, 40));
        refused("upload_interrupted", "night.png", file.length, 10, Arrays.copyOfRange(file, 10, 20));

        send("night.png", file, 0, 10);
        refused("upload_interrupted", "other.png", file.length, 10, Arrays.copyOfRange(file, 10, 20));
        assertTrue(this.uploads.isEmpty());
    }

    @Test
    public void whatCannotBeAnImageOfTheFolderIsRefusedBeforeItIsBuffered() throws Exception {
        byte[] file = image("png", 8, 8);

        refused("invalid_name", "../night.png", file.length, 0, file);
        refused("too_large", "night.png", ReceptionImages.MAX_BYTES + 1, 0, file);
        refused("invalid_image", "night.png", file.length, 0, new byte[0]);
        refused("invalid_image", "night.png", file.length - 1, 0, file);
        refused("invalid_image", "night.png", 0, 0, file);

        try {
            ReceptionImages.receive(folder() + "/missing", this.uploads, USER, "night.png", file.length, 0, file, 1_000L);
            fail("expected not_configured");
        } catch (CustomBadgeException e) {
            assertEquals("not_configured", e.getCode());
        }

        assertTrue(this.uploads.isEmpty());
        assertEquals(0, this.temp.getRoot().list().length);
    }

    @Test
    public void theBytesMustBeTheImageTheExtensionAnnounces() throws Exception {
        byte[] png = image("png", 8, 8);
        byte[] script = "<?php echo 1; ?>".getBytes(StandardCharsets.UTF_8);

        refused("invalid_image", "shell.png", script.length, 0, script);
        refused("invalid_image", "night.gif", png.length, 0, png);
        assertEquals(0, this.temp.getRoot().list().length);

        byte[] jpeg = image("jpeg", 8, 8);
        assertEquals(jpeg.length, send("night.jpg", jpeg, 0, jpeg.length));

        byte[] gif = image("gif", 8, 8);
        assertEquals(gif.length, send("night.gif", gif, 0, gif.length));

        byte[] webp = {'R', 'I', 'F', 'F', 4, 0, 0, 0, 'W', 'E', 'B', 'P'};
        assertEquals(webp.length, send("night.webp", webp, 0, webp.length));

        byte[] truncated = Arrays.copyOf(png, 12);
        refused("invalid_image", "cut.png", truncated.length, 0, truncated);

        byte[] huge = image("png", ReceptionImages.MAX_DIMENSION + 1, 1);
        refused("wrong_dimensions", "wide.png", huge.length, 0, huge);
    }

    @Test
    public void anUploadAbandonedHalfWayIsDroppedWhenTheNextOneStarts() throws Exception {
        byte[] file = image("png", 64, 48);

        ReceptionImages.receive(folder(), this.uploads, 1, "left.png", file.length, 0, Arrays.copyOf(file, 10), 1_000L);
        ReceptionImages.receive(folder(), this.uploads, 2, "right.png", file.length, 0, Arrays.copyOf(file, 10), 1_000L + ReceptionImages.UPLOAD_TTL_MS + 1);

        assertFalse(this.uploads.containsKey(1));
        assertTrue(this.uploads.containsKey(2));
    }
}
