package com.myares.olympus.battlepass;

import com.eu.habbo.Emulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Creates the Battle Pass tables and seeds the first season when none exists,
 * so a fresh hotel has something to show without touching the database by hand.
 */
public final class BattlePassMigration {
    public static final String[] TABLES = {"olympus_battlepass_seasons", "olympus_battlepass_tiers", "olympus_battlepass_progress", "olympus_battlepass_claims"};
    private static final Logger LOGGER = LoggerFactory.getLogger(BattlePassMigration.class);

    private static final int SEASON_DAYS = 60;
    private static final int TIER_COUNT = 20;
    private static final int XP_PER_TIER = 400;

    private BattlePassMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `olympus_battlepass_seasons` ("
                        + "`id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                        + "`name` VARCHAR(64) NOT NULL, "
                        + "`starts_at` INT NOT NULL, "
                        + "`ends_at` INT NOT NULL)");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `olympus_battlepass_tiers` ("
                        + "`id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                        + "`season_id` INT NOT NULL, "
                        + "`level` INT NOT NULL, "
                        + "`xp_required` INT NOT NULL, "
                        + "`reward_type` VARCHAR(16) NOT NULL, "
                        + "`amount` INT NOT NULL DEFAULT 0, "
                        + "`points_type` INT NOT NULL DEFAULT 0, "
                        + "`data` VARCHAR(64) NOT NULL DEFAULT '', "
                        + "UNIQUE KEY `season_level` (`season_id`, `level`))");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `olympus_battlepass_progress` ("
                        + "`user_id` INT NOT NULL, "
                        + "`season_id` INT NOT NULL, "
                        + "`login_days` INT NOT NULL DEFAULT 0, "
                        + "`last_login_day` INT NOT NULL DEFAULT 0, "
                        + "`online_seconds` INT NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (`user_id`, `season_id`))");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `olympus_battlepass_claims` ("
                        + "`user_id` INT NOT NULL, "
                        + "`tier_id` INT NOT NULL, "
                        + "`claimed_at` INT NOT NULL, "
                        + "PRIMARY KEY (`user_id`, `tier_id`))");
            }

            seedSettings(connection);

            if (!hasSeason(connection)) {
                seedFirstSeason(connection);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the Battle Pass tables", e);
        }
    }

    /* ConfigurationManager logs an error on every missing key, so the defaults live in the table.
       Checked key by key: batched INSERT IGNORE counts come back as SUCCESS_NO_INFO on MariaDB,
       which once left the keys in the table but never reloaded into the running config. */
    private static void seedSettings(Connection connection) throws SQLException {
        boolean added = false;

        added |= seedSetting(connection, BattlePassManager.CONFIG_XP_PER_LOGIN, BattlePassManager.DEFAULT_XP_PER_LOGIN);
        added |= seedSetting(connection, BattlePassManager.CONFIG_XP_PER_HOUR, BattlePassManager.DEFAULT_XP_PER_HOUR);

        if (added) {
            Emulator.getConfig().reload();
            LOGGER.info("Olympus UI -> Battle Pass XP settings added to emulator_settings.");
        }
    }

    private static boolean seedSetting(Connection connection, String key, int value) throws SQLException {
        try (PreparedStatement exists = connection.prepareStatement("SELECT 1 FROM `emulator_settings` WHERE `key` = ?")) {
            exists.setString(1, key);

            try (ResultSet set = exists.executeQuery()) {
                if (set.next()) return false;
            }
        }

        try (PreparedStatement insert = connection.prepareStatement("INSERT INTO `emulator_settings` (`key`, `value`) VALUES (?, ?)")) {
            insert.setString(1, key);
            insert.setString(2, String.valueOf(value));
            return insert.executeUpdate() == 1;
        }
    }

    private static boolean hasSeason(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet set = statement.executeQuery("SELECT 1 FROM `olympus_battlepass_seasons` LIMIT 1")) {
            return set.next();
        }
    }

    private static void seedFirstSeason(Connection connection) throws SQLException {
        int now = Emulator.getIntUnixTimestamp();
        int seasonId;

        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO `olympus_battlepass_seasons` (`name`, `starts_at`, `ends_at`) VALUES (?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, "Stagione 1");
            statement.setInt(2, now);
            statement.setInt(3, now + SEASON_DAYS * 86400);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) return;
                seasonId = keys.getInt(1);
            }
        }

        int diamondsType = Emulator.getConfig().getInt("seasonal.primary.type", 5);

        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO `olympus_battlepass_tiers` (`season_id`, `level`, `xp_required`, `reward_type`, `amount`, `points_type`, `data`) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            for (int level = 1; level <= TIER_COUNT; level++) {
                statement.setInt(1, seasonId);
                statement.setInt(2, level);
                statement.setInt(3, level * XP_PER_TIER);
                statement.setInt(6, 0);
                statement.setString(7, "");

                if (level % 10 == 0) {
                    statement.setString(4, BattlePassTier.REWARD_BADGE);
                    statement.setInt(5, 1);
                    statement.setString(7, level == 10 ? "ACH_AllTimeHotelPresence10" : "ACH_AllTimeHotelPresence20");
                } else if (level % 3 == 0) {
                    statement.setString(4, BattlePassTier.REWARD_POINTS);
                    statement.setInt(5, level * 2);
                    statement.setInt(6, diamondsType);
                } else if (level % 3 == 1) {
                    statement.setString(4, BattlePassTier.REWARD_CREDITS);
                    statement.setInt(5, level * 100);
                } else {
                    statement.setString(4, BattlePassTier.REWARD_PIXELS);
                    statement.setInt(5, level * 250);
                }

                statement.addBatch();
            }

            statement.executeBatch();
        }

        LOGGER.info("Olympus UI -> Battle Pass season {} seeded with {} tiers over {} days.", seasonId, TIER_COUNT, SEASON_DAYS);
    }
}
