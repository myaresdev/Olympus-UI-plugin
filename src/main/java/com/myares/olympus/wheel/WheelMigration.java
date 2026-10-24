package com.myares.olympus.wheel;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Creates the fortune wheel tables, seeds its emulator_settings and adds the
 * acc_wheeladmin permission (seeded from acc_supporttool) so the in-client
 * prize editor is reachable without touching the database by hand.
 */
public final class WheelMigration {
    public static final String[] TABLES = {"wheel_prizes", "wheel_user_state", "wheel_recent_wins"};
    private static final Logger LOGGER = LoggerFactory.getLogger(WheelMigration.class);

    private static final String SEED_PERMISSION = "acc_supporttool";

    private WheelMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `wheel_prizes` ("
                        + "`id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                        + "`type` VARCHAR(16) NOT NULL DEFAULT 'nothing', "
                        + "`value` VARCHAR(64) NOT NULL DEFAULT '', "
                        + "`amount` INT NOT NULL DEFAULT 1, "
                        + "`points_type` INT NOT NULL DEFAULT 5, "
                        + "`weight` INT NOT NULL DEFAULT 1, "
                        + "`label` VARCHAR(64) NOT NULL DEFAULT '', "
                        + "`enabled` TINYINT(1) NOT NULL DEFAULT 1, "
                        + "`sort_order` INT NOT NULL DEFAULT 0)");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `wheel_user_state` ("
                        + "`user_id` INT NOT NULL PRIMARY KEY, "
                        + "`free_spins` INT NOT NULL DEFAULT 0, "
                        + "`extra_spins` INT NOT NULL DEFAULT 0, "
                        + "`last_reset` INT NOT NULL DEFAULT 0)");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `wheel_recent_wins` ("
                        + "`id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                        + "`user_id` INT NOT NULL, "
                        + "`username` VARCHAR(64) NOT NULL DEFAULT '', "
                        + "`look` VARCHAR(255) NOT NULL DEFAULT '', "
                        + "`prize_label` VARCHAR(64) NOT NULL DEFAULT '', "
                        + "`won_at` INT NOT NULL DEFAULT 0)");
            }

            seedSettings(connection);
            seedPermission(connection);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the fortune wheel tables", e);
        }
    }

    private static void seedSettings(Connection connection) throws SQLException {
        boolean added = false;

        added |= seedSetting(connection, WheelManager.CONFIG_FREE_SPINS, WheelManager.DEFAULT_FREE_SPINS);
        added |= seedSetting(connection, WheelManager.CONFIG_SPIN_COST, WheelManager.DEFAULT_SPIN_COST);
        added |= seedSetting(connection, WheelManager.CONFIG_SPIN_COST_TYPE, WheelManager.DEFAULT_SPIN_COST_TYPE);

        if (added) {
            Emulator.getConfig().reload();
            LOGGER.info("Olympus UI -> fortune wheel settings added to emulator_settings.");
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

    private static void seedPermission(Connection connection) throws SQLException {
        if (SchemaSupport.columnExists(connection, "permissions", WheelManager.PERMISSION_ADMIN)) return;

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE `permissions` ADD COLUMN `" + WheelManager.PERMISSION_ADMIN + "` ENUM('0','1') NOT NULL DEFAULT '0'");

            if (SchemaSupport.columnExists(connection, "permissions", SEED_PERMISSION)) {
                statement.executeUpdate("UPDATE `permissions` SET `" + WheelManager.PERMISSION_ADMIN + "` = '1' WHERE `" + SEED_PERMISSION + "` <> '0'");
            }
        }

        Emulator.getGameEnvironment().getPermissionsManager().reload();
        LOGGER.info("Olympus UI -> permissions.{} added, seeded from {}.", WheelManager.PERMISSION_ADMIN, SEED_PERMISSION);
    }
}
