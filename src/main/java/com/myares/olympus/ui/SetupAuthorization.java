package com.myares.olympus.ui;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.security.SecureRandom;

/**
 * Writing the config is allowed from the machine running the emulator, or from anywhere with the
 * one-time token printed in the emulator log at start-up. There is no account yet at setup time.
 */
final class SetupAuthorization {
    static final String TOKEN_HEADER = "X-Olympus-Setup-Token";

    private static final char[] ALPHABET = "abcdefghijkmnpqrstuvwxyz23456789".toCharArray();
    private static final int TOKEN_LENGTH = 24;

    private final String token;

    SetupAuthorization() {
        this(generateToken());
    }

    SetupAuthorization(String token) {
        this.token = token;
    }

    String token() {
        return token;
    }

    boolean allows(SocketAddress remote, String presentedToken) {
        return isLoopback(remote) || (presentedToken != null && constantTimeEquals(token, presentedToken.trim()));
    }

    static boolean isLoopback(SocketAddress remote) {
        if (!(remote instanceof InetSocketAddress)) {
            return false;
        }
        InetAddress address = ((InetSocketAddress) remote).getAddress();
        return address != null && address.isLoopbackAddress();
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected.length() != actual.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < expected.length(); i++) {
            diff |= expected.charAt(i) ^ actual.charAt(i);
        }
        return diff == 0;
    }

    private static String generateToken() {
        SecureRandom random = new SecureRandom();
        StringBuilder token = new StringBuilder(TOKEN_LENGTH);
        for (int i = 0; i < TOKEN_LENGTH; i++) {
            token.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return token.toString();
    }
}
