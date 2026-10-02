package com.myares.olympus.attachments;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * A GIF or a voice message travels through the room as a normal chat line
 * prefixed with a marker, so every stock path (bubble broadcast, chat log,
 * mod tools) keeps working and the client only has to recognise the prefix.
 * The marker lines are built here, never from client text: the stock talk
 * handler still caps typed messages at hotel.chat.max.length, so a typed
 * "[gif]https://..." from a non-Klipy host cannot be forged into a bubble.
 */
public final class ChatAttachments {
    public static final String GIF_MARKER = "[gif]";
    public static final String VOICE_MARKER = "[voice]";

    public static final List<String> GIF_HOSTS = Arrays.asList("static.klipy.com", "static1.klipy.com", "static2.klipy.com");
    public static final int MAX_GIF_URL_LENGTH = 512;

    /** Stays under the emulator's 409600-byte frame budget (GameByteFrameDecoder). */
    public static final int MAX_VOICE_BYTES = 400 * 1024;
    public static final String VOICE_EXTENSION = ".webm";
    private static final byte[] EBML_MAGIC = {(byte) 0x1A, (byte) 0x45, (byte) 0xDF, (byte) 0xA3};

    private ChatAttachments() {
    }

    public static boolean isAllowedGifUrl(String url) {
        if (url == null || url.isEmpty() || url.length() > MAX_GIF_URL_LENGTH) return false;
        if (url.indexOf(' ') >= 0 || url.indexOf('\r') >= 0 || url.indexOf('\n') >= 0) return false;

        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            return false;
        }

        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) return false;

        return GIF_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT));
    }

    public static String gifMessage(String url) {
        return GIF_MARKER + url;
    }

    public static String voiceMessage(String url) {
        return VOICE_MARKER + url;
    }

    public static boolean isWebm(byte[] data) {
        if (data == null || data.length < EBML_MAGIC.length) return false;

        for (int i = 0; i < EBML_MAGIC.length; i++) {
            if (data[i] != EBML_MAGIC[i]) return false;
        }

        return true;
    }

    public static String voiceFileName(int userId, int timestamp) {
        return userId + "_" + timestamp + VOICE_EXTENSION;
    }

    /** Writes the recording untouched and returns its file name. */
    public static String writeVoice(String outputDirectory, int userId, int timestamp, byte[] webm) throws IOException {
        if (userId <= 0) throw new IOException("invalid user id " + userId);
        if (!isWebm(webm)) throw new IOException("not a WebM container (" + (webm == null ? 0 : webm.length) + " bytes)");
        if (webm.length > MAX_VOICE_BYTES) throw new IOException("recording too large: " + webm.length + " bytes");

        String fileName = voiceFileName(userId, timestamp);
        Path directory = Paths.get(outputDirectory);
        Files.createDirectories(directory);
        Files.write(directory.resolve(fileName), webm);

        return fileName;
    }

    public static String publicUrl(String base, String fileName) {
        if (base.isEmpty()) return fileName;

        return (base.endsWith("/") ? base : base + "/") + fileName;
    }
}
