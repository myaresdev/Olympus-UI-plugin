package com.myares.olympus.credits;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Attribution handshake. Right after login the server sends a random nonce;
 * the UI must answer HMAC-SHA256(key = credits digest, msg = nonce). The
 * digest is SHA-256 of the canonical JSON of OLYMPUS_CREDITS, baked into the
 * bundle by olympus-ui/scripts/credits-digest.mjs. A client that strips or
 * edits the credits gets a different key and is disconnected.
 */
public final class Credits {
    private static final Logger LOGGER = LoggerFactory.getLogger(Credits.class);

    public static final int CHALLENGE = 9460;
    public static final int RESPONSE = 9460;

    /** sha256 of the canonical JSON of OLYMPUS_CREDITS (olympus-ui/src/credits.ts); regenerate with `node -e "import('./scripts/credits-digest.mjs').then(m => console.log(m.creditsDigest()))"` in olympus-ui. */
    public static final String EXPECTED_DIGEST = "d06c81f341a75845eb5201fb8a045c8ce05b75a9671548306734d42b65ed96bc";

    public static final long TIMEOUT_MS = 15_000L;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<Integer, String> PENDING = new ConcurrentHashMap<>();

    private Credits() {
    }

    public static void challenge(Habbo habbo) {
        if (habbo == null || habbo.getClient() == null) return;

        int userId = habbo.getHabboInfo().getId();
        String nonce = randomNonce();

        PENDING.put(userId, nonce);
        habbo.getClient().sendResponse(new CreditsChallengeComposer(nonce));

        Emulator.getThreading().run(() -> {
            if (!PENDING.containsKey(userId)) return;

            PENDING.remove(userId);

            if (habbo.getClient() == null || !habbo.isOnline()) return;

            LOGGER.warn("Olympus UI -> {} never answered the credits challenge, disconnecting.", habbo.getHabboInfo().getUsername());
            habbo.getClient().getChannel().close();
        }, TIMEOUT_MS);
    }

    public static boolean verify(Habbo habbo, String answer) {
        if (habbo == null) return false;

        int userId = habbo.getHabboInfo().getId();
        String nonce = PENDING.remove(userId);

        if (nonce == null) return false;

        String expected = hmacSha256Hex(EXPECTED_DIGEST, nonce);

        return answer != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                answer.trim().toLowerCase().getBytes(StandardCharsets.US_ASCII));
    }

    public static void forget(int userId) {
        PENDING.remove(userId);
    }

    static String randomNonce() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return hex(bytes);
    }

    static String hmacSha256Hex(String key, String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return hex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
