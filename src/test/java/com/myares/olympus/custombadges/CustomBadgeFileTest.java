package com.myares.olympus.custombadges;

import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class CustomBadgeFileTest {
    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0xFFFF0000);
        image.setRGB(1, 0, 0xFF00FF00);
        image.setRGB(2, 0, 0x10FFFFFF);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    public void acceptsA40x40PngAndRefusesAnythingElse() throws Exception {
        assertEquals(40, CustomBadgeFile.decode(png(40, 40)).getWidth());

        assertRefused(png(39, 40), "wrong_dimensions");
        assertRefused("GIF89a....".getBytes(), "invalid_image");
        assertRefused(new byte[0], "empty");
        assertRefused(new byte[CustomBadgeFile.MAX_BYTES + 1], "too_large");
    }

    @Test
    public void anAnnouncedLengthIsNamedForWhatIsWrongWithIt() {
        assertNull(CustomBadgeFile.lengthProblem(1, 1));
        assertNull(CustomBadgeFile.lengthProblem(CustomBadgeFile.MAX_BYTES, CustomBadgeFile.MAX_BYTES));
        assertEquals("too_large", CustomBadgeFile.lengthProblem(CustomBadgeFile.MAX_BYTES + 1, CustomBadgeFile.MAX_BYTES + 1).getCode());
        assertEquals("invalid_image", CustomBadgeFile.lengthProblem(0, 100).getCode());
        assertEquals("invalid_image", CustomBadgeFile.lengthProblem(-5, 100).getCode());
        assertEquals("invalid_image", CustomBadgeFile.lengthProblem(200, 100).getCode());
    }

    @Test
    public void writesAnIndexedGifWithTransparencyIntoTheBadgeFolder() throws Exception {
        Path root = Files.createTempDirectory("olympus-badges");
        BufferedImage image = CustomBadgeFile.decode(png(40, 40));

        Path written = CustomBadgeFile.write(root.resolve("album1584").toString(), "CUSTAB12C-1", image);

        assertEquals("CUSTAB12C-1.gif", written.getFileName().toString());
        BufferedImage back = ImageIO.read(written.toFile());
        assertEquals(40, back.getWidth());
        assertEquals(0xFFFF0000, back.getRGB(0, 0));
        assertEquals(0xFF00FF00, back.getRGB(1, 0));
        assertEquals(0, (back.getRGB(2, 0) >>> 24) & 0xff);
        assertEquals(0, (back.getRGB(20, 20) >>> 24) & 0xff);

        CustomBadgeFile.delete(root.resolve("album1584").toString(), "CUSTAB12C-1");
        assertTrue(!Files.exists(written));
    }

    @Test
    public void badgeIdsFollowThePolarisPattern() {
        assertTrue(CustomBadges.isCustomBadgeId("CUSTAB12C-1700000000"));
        assertTrue(!CustomBadges.isCustomBadgeId("ACH_BasicClub1"));
        assertTrue(!CustomBadges.isCustomBadgeId("CUSTab12c-1"));
        assertTrue(!CustomBadges.isCustomBadgeId("../CUSTAB12C-1"));
        assertEquals("ab cd", CustomBadges.sanitize(" ab\u0001 cd\n", 64));
        assertEquals("abc", CustomBadges.sanitize("abcdef", 3));
    }

    private static void assertRefused(byte[] data, String code) {
        try {
            CustomBadgeFile.decode(data);
            fail("expected " + code);
        } catch (CustomBadgeException e) {
            assertEquals(code, e.getCode());
        }
    }
}
