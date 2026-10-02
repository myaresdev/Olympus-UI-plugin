package com.myares.olympus.attachments;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ChatAttachmentsTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static byte[] webm(int length) {
        byte[] data = new byte[length];
        Arrays.fill(data, (byte) 0x42);
        data[0] = (byte) 0x1A;
        data[1] = (byte) 0x45;
        data[2] = (byte) 0xDF;
        data[3] = (byte) 0xA3;
        return data;
    }

    @Test
    public void acceptsOnlyHttpsKlipyMedia() {
        assertTrue(ChatAttachments.isAllowedGifUrl("https://static.klipy.com/ii/abc/def.gif"));
        assertTrue(ChatAttachments.isAllowedGifUrl("https://static1.klipy.com/ii/abc/def.webp"));
        assertTrue(ChatAttachments.isAllowedGifUrl("https://STATIC.klipy.com/x.gif"));
        assertTrue(ChatAttachments.isAllowedGifUrl("https://static2.klipy.com/x.gif"));

        assertFalse(ChatAttachments.isAllowedGifUrl(null));
        assertFalse(ChatAttachments.isAllowedGifUrl(""));
        assertFalse(ChatAttachments.isAllowedGifUrl("http://static.klipy.com/x.gif"));
        assertFalse(ChatAttachments.isAllowedGifUrl("https://klipy.com/x.gif"));
        assertFalse(ChatAttachments.isAllowedGifUrl("https://static.klipy.com.evil.io/x.gif"));
        assertFalse(ChatAttachments.isAllowedGifUrl("https://evil.io/static.klipy.com/x.gif"));
        assertFalse(ChatAttachments.isAllowedGifUrl("https://user@static.klipy.com/x.gif"));
        assertFalse(ChatAttachments.isAllowedGifUrl("https://static.klipy.com/x.gif ciao"));
        assertFalse(ChatAttachments.isAllowedGifUrl("javascript:alert(1)"));
    }

    @Test
    public void rejectsOverlongUrls() {
        StringBuilder url = new StringBuilder("https://static.klipy.com/");
        while (url.length() <= ChatAttachments.MAX_GIF_URL_LENGTH) url.append('a');

        assertFalse(ChatAttachments.isAllowedGifUrl(url.toString()));
    }

    @Test
    public void buildsMarkerLines() {
        assertEquals("[gif]https://static.klipy.com/x.gif", ChatAttachments.gifMessage("https://static.klipy.com/x.gif"));
        assertEquals("[voice]http://h/v/7_1.webm", ChatAttachments.voiceMessage("http://h/v/7_1.webm"));
        assertEquals("http://h/voice/7_1.webm", ChatAttachments.publicUrl("http://h/voice", "7_1.webm"));
        assertEquals("http://h/voice/7_1.webm", ChatAttachments.publicUrl("http://h/voice/", "7_1.webm"));
    }

    @Test
    public void writesTheRecordingUntouched() throws IOException {
        byte[] data = webm(2048);
        File directory = folder.newFolder("voice");

        String fileName = ChatAttachments.writeVoice(directory.getPath(), 7, 1700000000, data);

        assertEquals("7_1700000000.webm", fileName);
        assertArrayEquals(data, Files.readAllBytes(new File(directory, fileName).toPath()));
    }

    @Test
    public void refusesNonWebmAndOversizedRecordings() throws IOException {
        File directory = folder.newFolder("voice");

        try {
            ChatAttachments.writeVoice(directory.getPath(), 7, 1, new byte[]{1, 2, 3, 4, 5});
            fail("expected an IOException for a non-WebM payload");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("WebM"));
        }

        try {
            ChatAttachments.writeVoice(directory.getPath(), 7, 1, webm(ChatAttachments.MAX_VOICE_BYTES + 1));
            fail("expected an IOException for an oversized payload");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("too large"));
        }

        assertEquals(0, directory.list().length);
    }
}
