package com.myares.olympus.ui;

import com.myares.olympus.vendor.jbcrypt.BCrypt;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PasswordHashTest {
    /* bcrypt("secret", cost 4) as PHP's password_hash writes it. */
    private static final String PHP_HASH = "$2y$" + BCrypt.hashpw("secret", BCrypt.gensalt(4)).substring(4);

    @Test
    public void phpStyleHashesAreAccepted() {
        assertTrue(PasswordHash.isSupported(PHP_HASH));
        assertTrue(PasswordHash.matches(PHP_HASH, "secret"));
        assertFalse(PasswordHash.matches(PHP_HASH, "Secret"));
        assertFalse(PasswordHash.matches(PHP_HASH, ""));
        assertFalse(PasswordHash.matches(PHP_HASH, null));
    }

    @Test
    public void legacyAndBrokenHashesAreRejectedNotGuessed() {
        assertFalse(PasswordHash.isSupported("5ebe2294ecd0e0f08eab7690d2a6ee69"));
        assertFalse(PasswordHash.isSupported(null));
        assertFalse(PasswordHash.isSupported("$2y$10$short"));
        assertFalse(PasswordHash.matches("5ebe2294ecd0e0f08eab7690d2a6ee69", "secret"));
    }
}
