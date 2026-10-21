package com.myares.olympus.ui;

import com.myares.olympus.vendor.jbcrypt.BCrypt;

/**
 * Checks a CMS password hash. Every PHP CMS around (Atom, Laravel, {@code password_hash})
 * writes bcrypt with the {@code $2y$} prefix; jBCrypt only understands {@code $2a$}, and the
 * two are the same algorithm, so the prefix is rewritten before checking.
 */
final class PasswordHash {
    private PasswordHash() {
    }

    static boolean isSupported(String hash) {
        return hash != null && hash.length() == 60 && hash.matches("^\\$2[abxy]\\$\\d{2}\\$.*");
    }

    static boolean matches(String hash, String password) {
        if (!isSupported(hash) || password == null || password.isEmpty()) {
            return false;
        }
        String normalized = "$2a$" + hash.substring(4);
        try {
            return BCrypt.checkpw(password, normalized);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
