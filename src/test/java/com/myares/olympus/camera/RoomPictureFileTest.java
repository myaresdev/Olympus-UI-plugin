package com.myares.olympus.camera;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class RoomPictureFileTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0xFFFF0000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    public void writesTheOriginalPngAndAHalfSizeCopy() throws IOException {
        byte[] png = png(320, 320);
        File directory = folder.newFolder("camera");

        String fileName = RoomPictureFile.write(directory.getPath(), 7, 1700000000, png);

        assertEquals("7_1700000000.png", fileName);
        assertArrayEquals(png, java.nio.file.Files.readAllBytes(new File(directory, fileName).toPath()));

        BufferedImage small = ImageIO.read(new File(directory, "7_1700000000_small.png"));
        assertEquals(160, small.getWidth());
        assertEquals(160, small.getHeight());
    }

    @Test
    public void createsTheOutputDirectoryWhenMissing() throws IOException {
        File directory = new File(folder.getRoot(), "usercontent/camera");

        RoomPictureFile.write(directory.getPath(), 7, 1, png(2, 2));

        assertTrue(new File(directory, "7_1.png").isFile());
        assertTrue(new File(directory, "7_1_small.png").isFile());
    }

    @Test
    public void rejectsNonPngAndOversizedImages() throws IOException {
        try {
            RoomPictureFile.decode("not a png".getBytes());
            fail("expected IOException");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("not a PNG"));
        }

        try {
            RoomPictureFile.decode(png(RoomPictureFile.MAX_DIMENSION + 1, 1));
            fail("expected IOException");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("too large"));
        }
    }

    @Test
    public void halfSizeNeverCollapsesToZero() {
        BufferedImage small = RoomPictureFile.halfSize(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB));

        assertEquals(1, small.getWidth());
        assertEquals(1, small.getHeight());
    }

    @Test
    public void publicUrlJoinsBaseAndFileNameWithASingleSlash() {
        assertEquals("http://h/camera/7_1.png", SaveRoomPictureEvent.publicUrl("http://h/camera/", "7_1.png"));
        assertEquals("http://h/camera/7_1.png", SaveRoomPictureEvent.publicUrl("http://h/camera", "7_1.png"));
        assertEquals("7_1.png", SaveRoomPictureEvent.publicUrl("", "7_1.png"));
    }
}
