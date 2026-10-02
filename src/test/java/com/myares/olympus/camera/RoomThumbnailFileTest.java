package com.myares.olympus.camera;

import org.junit.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RoomThumbnailFileTest {
    private static byte[] png(int payload) {
        byte[] data = new byte[8 + payload];
        byte[] magic = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        System.arraycopy(magic, 0, data, 0, 8);
        return data;
    }

    @Test
    public void acceptsOnlyAPngWithinTheSizeCap() {
        assertTrue(RoomThumbnailFile.isPng(png(16)));
        assertFalse(RoomThumbnailFile.isPng(null));
        assertFalse(RoomThumbnailFile.isPng(png(0)));
        assertFalse(RoomThumbnailFile.isPng("GIF89a....".getBytes()));
        assertFalse(RoomThumbnailFile.isPng(png(RoomThumbnailFile.MAX_BYTES)));
    }

    @Test
    public void writesRoomIdPngIntoTheServedFolder() throws IOException {
        Path root = Files.createTempDirectory("olympus-thumbs");
        String directory = root.resolve("camera").resolve("thumbnail").toString() + "/";
        byte[] png = png(32);

        Path written = RoomThumbnailFile.write(directory, 42, png);

        assertEquals("42.png", written.getFileName().toString());
        assertArrayEquals(png, Files.readAllBytes(written));
        assertTrue(Files.isDirectory(written.getParent()));
    }

    @Test(expected = IOException.class)
    public void refusesToWriteSomethingThatIsNotAPng() throws IOException {
        RoomThumbnailFile.write(Files.createTempDirectory("olympus-thumbs").toString(), 42, "nope".getBytes());
    }
}
