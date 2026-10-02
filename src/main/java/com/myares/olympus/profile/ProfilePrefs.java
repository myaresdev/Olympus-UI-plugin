package com.myares.olympus.profile;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-user privacy preferences Arcturus 3.5.5 stores but never reads ({@code users_settings.hide_online},
 * {@code volume_soundboard}) plus the ones it lacks ({@code hide_profile}). Rows are cached per user and
 * refreshed on every write, so an offline user's profile reads the same values as an online one.
 */
public final class ProfilePrefs {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProfilePrefs.class);

    static final String TABLE = "users_settings";
    static final String HIDE_PROFILE = "hide_profile";

    public static final class Prefs {
        public final boolean hideOnline;
        public final boolean hideProfile;
        public final int volumeSoundboard;

        Prefs(boolean hideOnline, boolean hideProfile, int volumeSoundboard) {
            this.hideOnline = hideOnline;
            this.hideProfile = hideProfile;
            this.volumeSoundboard = volumeSoundboard;
        }
    }

    private static final Prefs DEFAULTS = new Prefs(false, false, 80);
    private static final ConcurrentHashMap<Integer, Prefs> CACHE = new ConcurrentHashMap<>();

    private ProfilePrefs() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (SchemaSupport.columnExists(connection, TABLE, HIDE_PROFILE)) return;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("ALTER TABLE `" + TABLE + "` ADD COLUMN `" + HIDE_PROFILE + "` ENUM('0','1') NOT NULL DEFAULT '0'");
            }
            LOGGER.info("Olympus UI -> column {}.{} created.", TABLE, HIDE_PROFILE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not add " + TABLE + "." + HIDE_PROFILE, e);
        }
    }

    public static Prefs of(int userId) {
        return CACHE.computeIfAbsent(userId, ProfilePrefs::load);
    }

    public static void forget(int userId) {
        CACHE.remove(userId);
    }

    /* The game privacy packet: the two Arcturus flags live on HabboStats (persisted by its own run()), the rest here. */
    public static void saveGamePrivacy(Habbo habbo, boolean hideOnline, boolean blockFollowing, boolean blockFriendRequests, boolean hideProfile) {
        habbo.getHabboStats().blockFollowing = blockFollowing;
        habbo.getHabboStats().blockFriendRequests = blockFriendRequests;

        int userId = habbo.getHabboInfo().getId();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE `" + TABLE + "` SET hide_online = ?, `" + HIDE_PROFILE + "` = ? WHERE user_id = ? LIMIT 1")) {
            statement.setString(1, hideOnline ? "1" : "0");
            statement.setString(2, hideProfile ? "1" : "0");
            statement.setInt(3, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save privacy of user " + userId, e);
        }

        CACHE.put(userId, new Prefs(hideOnline, hideProfile, of(userId).volumeSoundboard));
    }

    private static Prefs load(int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT hide_online, `" + HIDE_PROFILE + "`, volume_soundboard FROM `" + TABLE + "` WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return DEFAULTS;

                return new Prefs("1".equals(set.getString("hide_online")),
                        "1".equals(set.getString(HIDE_PROFILE)),
                        set.getInt("volume_soundboard"));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read privacy of user {}", userId, e);
            return DEFAULTS;
        }
    }
}
