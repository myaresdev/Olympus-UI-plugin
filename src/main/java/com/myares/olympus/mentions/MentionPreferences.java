package com.myares.olympus.mentions;

import com.eu.habbo.Emulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * users_settings.mentions_enabled / mass_mentions_enabled come from the Polaris
 * schema; Arcturus' HabboStats never reads them, so they are looked up here and
 * cached for the session. A missing row means both enabled, as the columns default.
 */
final class MentionPreferences {
    private static final Logger LOGGER = LoggerFactory.getLogger(MentionPreferences.class);

    private static final int ENABLED = 1;
    private static final int MASS_ENABLED = 2;

    private final ConcurrentHashMap<Integer, Integer> flags = new ConcurrentHashMap<>();

    boolean accepts(int userId, boolean broadcast) {
        int value = this.flags.computeIfAbsent(userId, MentionPreferences::load);

        if ((value & ENABLED) == 0) return false;

        return !broadcast || (value & MASS_ENABLED) != 0;
    }

    void forget(int userId) {
        this.flags.remove(userId);
    }

    private static int load(int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT mentions_enabled, mass_mentions_enabled FROM users_settings WHERE user_id = ?")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return ENABLED | MASS_ENABLED;

                int value = 0;
                if ("1".equals(set.getString("mentions_enabled"))) value |= ENABLED;
                if ("1".equals(set.getString("mass_mentions_enabled"))) value |= MASS_ENABLED;
                return value;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read mention preferences of user {}", userId, e);
            return ENABLED | MASS_ENABLED;
        }
    }
}
