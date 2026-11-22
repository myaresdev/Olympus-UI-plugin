package com.myares.olympus.nickicons;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What a custom prefix may contain. The text is drawn next to the name for the whole room, so the
 * client's own checks are repeated here; the effect and font ids are the ones Olympus-UI lists in
 * PrefixUtils.ts.
 */
final class PrefixRules {
    static final int MAX_TEXT_LENGTH = 50;
    static final int MAX_ICON_LENGTH = 16;
    static final int MAX_COLOR_LENGTH = 255;

    static final Set<String> FONTS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "", "pixel", "cherry", "vampiro")));
    static final Set<String> EFFECTS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "", "glow", "shadow", "italic", "outline", "underline", "pulse", "bounce", "wave", "shake",
            "discord-neon", "cartoon", "toon", "pop", "bold-glow", "rainbow", "frost", "gold", "glitch",
            "fire", "matrix", "sparkle")));

    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private PrefixRules() {
    }

    /* The trimmed text, or null when it cannot be a prefix. */
    static String cleanText(String raw, int maxLength) {
        if (raw == null) return null;

        String text = raw.trim();
        if (text.isEmpty() || text.length() > Math.min(maxLength, MAX_TEXT_LENGTH)) return null;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            // Format characters are invisible: they would hide a blocked word or fake an empty prefix.
            if (isMarkup(c) || Character.getType(c) == Character.FORMAT) return null;
        }

        return text;
    }

    /* An emoji, which may carry joiners: only markup and control characters are refused. */
    static boolean validIcon(String icon) {
        if (icon == null || icon.length() > MAX_ICON_LENGTH) return false;

        for (int i = 0; i < icon.length(); i++) {
            if (isMarkup(icon.charAt(i))) return false;
        }

        return true;
    }

    /* One colour for the whole text, or a comma-separated list read one per character. */
    static boolean validColor(String color, String text) {
        if (color == null || color.isEmpty() || color.length() > MAX_COLOR_LENGTH) return false;

        String[] parts = color.split(",", -1);
        if (parts.length > text.codePointCount(0, text.length())) return false;

        for (String part : parts) {
            if (!HEX_COLOR.matcher(part).matches()) return false;
        }

        return true;
    }

    /* Lower case, accents taken off and invisible characters removed. */
    static String fold(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKD)
                .replaceAll("[\\p{M}\\p{Cf}]", "")
                .toLowerCase(Locale.ROOT);
    }

    static boolean containsBlocked(String text, Collection<String> words) {
        String lower = text.toLowerCase(Locale.ROOT);
        String folded = fold(text);

        for (String word : words) {
            if (word == null) continue;

            String key = word.trim().toLowerCase(Locale.ROOT);
            if (key.isEmpty()) continue;
            if (lower.contains(key)) return true;

            String foldedKey = fold(key);
            if (!foldedKey.isEmpty() && folded.contains(foldedKey)) return true;
        }

        return false;
    }

    static List<String> parseBlacklist(String setting) {
        List<String> words = new ArrayList<>();
        if (setting == null) return words;

        for (String word : setting.split(";")) {
            if (!word.trim().isEmpty()) words.add(word.trim());
        }

        return words;
    }

    private static boolean isMarkup(char c) {
        return Character.isISOControl(c) || c == '<' || c == '>';
    }
}
