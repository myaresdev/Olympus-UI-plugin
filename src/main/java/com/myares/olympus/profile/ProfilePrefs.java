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
 * Per-user preferences Arcturus 3.5.5 stores but never reads ({@code users_settings.hide_online},
 * {@code volume_soundboard}) plus the ones it lacks: profile visibility, the chat preferences (2506),
 * the friend-online indicator (818) and the wired whisper switch (1226). Rows are cached per user and
 * refreshed on every write, so an offline user's profile reads the same values as an online one.
 */
public final class ProfilePrefs {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProfilePrefs.class);

    public static final String TABLE = "users_settings";
    public static final String HIDE_PROFILE = "hide_profile";
    public static final String CHAT_MODE = "chat_mode";
    public static final String CHAT_BUBBLE_WIDTH = "chat_bubble_width";
    public static final String CHAT_SCROLL_SPEED = "chat_scroll_speed";
    public static final String ONLINE_INDICATOR = "online_indicator_preference";
    public static final String WIRED_WHISPER_DISABLED = "wired_whisper_disabled";

    public static final class Prefs {
        public final boolean hideOnline;
        public final boolean hideProfile;
        public final int volumeSoundboard;
        /** 0 free flow, 1 line by line. */
        public final int chatMode;
        /** 0 wide, 1 normal, 2 thin. */
        public final int chatBubbleWidth;
        /** 0 fast, 1 normal, 2 slow. */
        public final int chatScrollSpeed;
        /** 0 everyone, 1 friends, 2 nobody. */
        public final int onlineIndicatorPreference;
        public final boolean wiredWhisperDisabled;

        Prefs(boolean hideOnline, boolean hideProfile, int volumeSoundboard, int chatMode, int chatBubbleWidth, int chatScrollSpeed, int onlineIndicatorPreference, boolean wiredWhisperDisabled) {
            this.hideOnline = hideOnline;
            this.hideProfile = hideProfile;
            this.volumeSoundboard = volumeSoundboard;
            this.chatMode = chatMode;
            this.chatBubbleWidth = chatBubbleWidth;
            this.chatScrollSpeed = chatScrollSpeed;
            this.onlineIndicatorPreference = onlineIndicatorPreference;
            this.wiredWhisperDisabled = wiredWhisperDisabled;
        }

        Prefs withPrivacy(boolean hideOnline, boolean hideProfile) {
            return new Prefs(hideOnline, hideProfile, volumeSoundboard, chatMode, chatBubbleWidth, chatScrollSpeed, onlineIndicatorPreference, wiredWhisperDisabled);
        }

        Prefs withSoundboard(int volumeSoundboard) {
            return new Prefs(hideOnline, hideProfile, volumeSoundboard, chatMode, chatBubbleWidth, chatScrollSpeed, onlineIndicatorPreference, wiredWhisperDisabled);
        }

        Prefs withChat(int chatMode, int chatBubbleWidth, int chatScrollSpeed) {
            return new Prefs(hideOnline, hideProfile, volumeSoundboard, chatMode, chatBubbleWidth, chatScrollSpeed, onlineIndicatorPreference, wiredWhisperDisabled);
        }

        Prefs withOnlineIndicator(int onlineIndicatorPreference) {
            return new Prefs(hideOnline, hideProfile, volumeSoundboard, chatMode, chatBubbleWidth, chatScrollSpeed, onlineIndicatorPreference, wiredWhisperDisabled);
        }

        Prefs withWiredWhisperDisabled(boolean wiredWhisperDisabled) {
            return new Prefs(hideOnline, hideProfile, volumeSoundboard, chatMode, chatBubbleWidth, chatScrollSpeed, onlineIndicatorPreference, wiredWhisperDisabled);
        }
    }

    private static final Prefs DEFAULTS = new Prefs(false, false, 80, 0, 1, 1, 0, false);
    private static final ConcurrentHashMap<Integer, Prefs> CACHE = new ConcurrentHashMap<>();

    private ProfilePrefs() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            addColumn(connection, HIDE_PROFILE, "ENUM('0','1') NOT NULL DEFAULT '0'");
            addColumn(connection, CHAT_MODE, "TINYINT(1) NOT NULL DEFAULT 0");
            addColumn(connection, CHAT_BUBBLE_WIDTH, "TINYINT(1) NOT NULL DEFAULT 1");
            addColumn(connection, CHAT_SCROLL_SPEED, "TINYINT(1) NOT NULL DEFAULT 1");
            addColumn(connection, ONLINE_INDICATOR, "TINYINT(1) NOT NULL DEFAULT 0");
            addColumn(connection, WIRED_WHISPER_DISABLED, "ENUM('0','1') NOT NULL DEFAULT '0'");
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not migrate " + TABLE, e);
        }
    }

    private static void addColumn(Connection connection, String column, String definition) throws SQLException {
        if (SchemaSupport.columnExists(connection, TABLE, column)) return;

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE `" + TABLE + "` ADD COLUMN `" + column + "` " + definition);
        }
        LOGGER.info("Olympus UI -> column {}.{} created.", TABLE, column);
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

        savePrivacy(habbo.getHabboInfo().getId(), hideOnline, hideProfile);
    }

    public static void savePrivacy(int userId, boolean hideOnline, boolean hideProfile) {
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

        CACHE.put(userId, of(userId).withPrivacy(hideOnline, hideProfile));
    }

    public static void saveSoundboardVolume(int userId, int volume) {
        volume = clamp(volume, 100);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE `" + TABLE + "` SET volume_soundboard = ? WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, volume);
            statement.setInt(2, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save the soundboard volume of user " + userId, e);
        }

        CACHE.put(userId, of(userId).withSoundboard(volume));
    }

    public static void saveChatPreferences(int userId, int chatMode, int chatBubbleWidth, int chatScrollSpeed) {
        chatMode = clamp(chatMode, 1);
        chatBubbleWidth = clamp(chatBubbleWidth, 2);
        chatScrollSpeed = clamp(chatScrollSpeed, 2);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE `" + TABLE + "` SET `" + CHAT_MODE + "` = ?, `" + CHAT_BUBBLE_WIDTH + "` = ?, `" + CHAT_SCROLL_SPEED + "` = ? WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, chatMode);
            statement.setInt(2, chatBubbleWidth);
            statement.setInt(3, chatScrollSpeed);
            statement.setInt(4, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save chat preferences of user " + userId, e);
        }

        CACHE.put(userId, of(userId).withChat(chatMode, chatBubbleWidth, chatScrollSpeed));
    }

    public static void saveOnlineIndicator(int userId, int preference) {
        preference = clamp(preference, 2);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE `" + TABLE + "` SET `" + ONLINE_INDICATOR + "` = ? WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, preference);
            statement.setInt(2, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save online indicator preference of user " + userId, e);
        }

        CACHE.put(userId, of(userId).withOnlineIndicator(preference));
    }

    public static void saveWiredWhisperDisabled(int userId, boolean disabled) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE `" + TABLE + "` SET `" + WIRED_WHISPER_DISABLED + "` = ? WHERE user_id = ? LIMIT 1")) {
            statement.setString(1, disabled ? "1" : "0");
            statement.setInt(2, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save wired whisper preference of user " + userId, e);
        }

        CACHE.put(userId, of(userId).withWiredWhisperDisabled(disabled));
    }

    static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }

    private static Prefs load(int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT hide_online, `" + HIDE_PROFILE + "`, volume_soundboard, `" + CHAT_MODE + "`, `" + CHAT_BUBBLE_WIDTH + "`, `"
                             + CHAT_SCROLL_SPEED + "`, `" + ONLINE_INDICATOR + "`, `" + WIRED_WHISPER_DISABLED + "` FROM `" + TABLE + "` WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return DEFAULTS;

                return new Prefs("1".equals(set.getString("hide_online")),
                        "1".equals(set.getString(HIDE_PROFILE)),
                        set.getInt("volume_soundboard"),
                        set.getInt(CHAT_MODE),
                        set.getInt(CHAT_BUBBLE_WIDTH),
                        set.getInt(CHAT_SCROLL_SPEED),
                        set.getInt(ONLINE_INDICATOR),
                        "1".equals(set.getString(WIRED_WHISPER_DISABLED)));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read preferences of user {}", userId, e);
            return DEFAULTS;
        }
    }
}
