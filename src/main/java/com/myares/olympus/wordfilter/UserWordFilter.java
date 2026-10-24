package com.myares.olympus.wordfilter;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The personal word filter (packets 145 / 68 / 1996 -> 3883 / 3333): words a user does not want to
 * read. The list is per recipient, so masking happens when the chat packet leaves for that user
 * ({@link ChatMasking}), not when the sender talks.
 */
public final class UserWordFilter {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserWordFilter.class);

    public static final int GET_CUSTOM_FILTER = 145;
    public static final int ADD_CUSTOM_FILTER_WORD = 68;
    public static final int REMOVE_CUSTOM_FILTER_WORD = 1996;
    public static final int CUSTOM_FILTER_RESULT = 3883;
    public static final int MODIFY_CUSTOM_FILTER_RESULT = 3333;

    public static final int RESULT_FAILED = 0;
    public static final int RESULT_ADDED = 1;
    public static final int RESULT_REMOVED = 3;

    public static final String MASK = "bobba";
    static final int MAX_WORD_LENGTH = 64;
    public static final String TABLE = "olympus_user_wordfilter";

    private static final ConcurrentHashMap<Integer, List<String>> CACHE = new ConcurrentHashMap<>();

    private UserWordFilter() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                        + "`user_id` INT(11) NOT NULL, "
                        + "`word` VARCHAR(" + MAX_WORD_LENGTH + ") NOT NULL, "
                        + "PRIMARY KEY (`user_id`, `word`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }
            LOGGER.info("Olympus UI -> table {} created.", TABLE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create " + TABLE, e);
        }
    }

    public static int maxWords() {
        return Math.max(1, Emulator.getConfig().getInt("olympus.wordfilter.max", 50));
    }

    public static List<String> of(int userId) {
        return new ArrayList<>(words(userId));
    }

    public static boolean hasWords(int userId) {
        return !words(userId).isEmpty();
    }

    public static void forget(int userId) {
        CACHE.remove(userId);
    }

    /* Returns false when nothing changed (blank, too long, already listed or list full). */
    public static boolean add(int userId, String rawWord) {
        String word = normalize(rawWord);
        if (word.isEmpty()) return false;

        List<String> current = words(userId);
        if (current.contains(word) || current.size() >= maxWords()) return false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT IGNORE INTO `" + TABLE + "` (user_id, word) VALUES (?, ?)")) {
            statement.setInt(1, userId);
            statement.setString(2, word);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not add filter word for user " + userId, e);
            return false;
        }

        CACHE.remove(userId);
        return true;
    }

    public static boolean remove(int userId, String rawWord) {
        String word = normalize(rawWord);
        if (word.isEmpty() || !words(userId).contains(word)) return false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + TABLE + "` WHERE user_id = ? AND word = ? LIMIT 1")) {
            statement.setInt(1, userId);
            statement.setString(2, word);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not remove filter word for user " + userId, e);
            return false;
        }

        CACHE.remove(userId);
        return true;
    }

    /** Masks the recipient's words in {@code text}; returns {@code text} itself when nothing matched. */
    public static String mask(int userId, String text) {
        return mask(words(userId), text);
    }

    static String mask(List<String> words, String text) {
        if (text == null || text.isEmpty() || words.isEmpty()) return text;

        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.length() != text.length()) return maskSlow(words, text);

        StringBuilder out = null;
        for (String word : words) {
            int from = 0;
            int at;
            while ((at = lower.indexOf(word, from)) >= 0) {
                if (out == null) out = new StringBuilder(text);
                out.replace(at, at + word.length(), MASK);
                lower = lower.substring(0, at) + MASK + lower.substring(at + word.length());
                from = at + MASK.length();
            }
        }

        return out == null ? text : out.toString();
    }

    /* Case folding changed the length (rare scripts): fall back to a regex per word. */
    private static String maskSlow(List<String> words, String text) {
        String result = text;
        for (String word : words) {
            result = java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(word), java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE)
                    .matcher(result).replaceAll(MASK);
        }
        return result;
    }

    static String normalize(String rawWord) {
        if (rawWord == null) return "";

        String word = rawWord.trim().toLowerCase(Locale.ROOT);
        if (word.length() > MAX_WORD_LENGTH) return "";

        return word;
    }

    private static List<String> words(int userId) {
        return CACHE.computeIfAbsent(userId, UserWordFilter::load);
    }

    private static List<String> load(int userId) {
        List<String> words = new ArrayList<>();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT word FROM `" + TABLE + "` WHERE user_id = ? ORDER BY word")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    words.add(set.getString("word"));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read filter words of user {}", userId, e);
        }

        return Collections.unmodifiableList(words);
    }
}
