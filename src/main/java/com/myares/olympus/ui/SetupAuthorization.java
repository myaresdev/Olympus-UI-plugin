package com.myares.olympus.ui;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.security.SecureRandom;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Writing the config needs the one-time token printed in the emulator log at start-up, or a
 * session token issued after a CMS account of sufficient rank confirmed its password
 * ({@link SetupApi}). Loopback gets no shortcut: the wizard asks everyone, so a browser left open
 * on the emulator's machine cannot rewrite the client config unchallenged.
 */
final class SetupAuthorization {
    static final String TOKEN_HEADER = "X-Olympus-Setup-Token";

    private static final char[] ALPHABET = "abcdefghijkmnpqrstuvwxyz23456789".toCharArray();
    private static final int TOKEN_LENGTH = 24;
    static final long SESSION_TTL_MS = 30 * 60 * 1000L;

    private final String token;
    private final Map<String, Long> sessions = new ConcurrentHashMap<>();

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
        return allows(remote, presentedToken, System.currentTimeMillis());
    }

    boolean allows(SocketAddress remote, String presentedToken, long now) {
        if (presentedToken == null) {
            return false;
        }
        String presented = presentedToken.trim();
        return constantTimeEquals(token, presented) || isLiveSession(presented, now);
    }

    /** A fresh token valid for {@link #SESSION_TTL_MS}; expired ones are dropped on the way. */
    String issueSession(long now) {
        for (Iterator<Map.Entry<String, Long>> it = sessions.entrySet().iterator(); it.hasNext(); ) {
            if (it.next().getValue() <= now) {
                it.remove();
            }
        }
        String session = generateToken();
        sessions.put(session, now + SESSION_TTL_MS);
        return session;
    }

    private boolean isLiveSession(String presented, long now) {
        Long expiry = sessions.get(presented);
        return expiry != null && expiry > now;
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
