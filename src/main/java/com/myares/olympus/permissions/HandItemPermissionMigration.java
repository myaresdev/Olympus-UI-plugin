package com.myares.olympus.permissions;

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
 * Olympus-UI's hand item window picks an item up through the stock `:handitem N`
 * command, the only channel Arcturus offers for one's own hand. Make sure the
 * command exists (its permission column and its chat keys) and, once, open it
 * to every rank: stock ships it closed for members. The seed is recorded in
 * emulator_settings so a hotel that later closes it again is left alone.
 */
public final class HandItemPermissionMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(HandItemPermissionMigration.class);

    public static final String COLUMN = "cmd_hand_item";
    public static final String TEXT_KEY = "commands.keys.cmd_hand_item";
    public static final String TEXT_DEFAULT = "handitem;item;hand";
    public static final String SEEDED_KEY = "olympus.handitems.permission_seeded";

    private HandItemPermissionMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            boolean ranksChanged = false;

            if (!SchemaSupport.columnExists(connection, "permissions", COLUMN)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("ALTER TABLE `permissions` ADD COLUMN `" + COLUMN + "` ENUM('0','1','2') NOT NULL DEFAULT '1'");
                }

                LOGGER.info("Olympus UI -> permissions.{} added.", COLUMN);
                ranksChanged = true;
            }

            if (!rowExists(connection, "SELECT 1 FROM `emulator_texts` WHERE `key` = ?", TEXT_KEY)) {
                // register() inserts the row itself and updates the running texts.
                Emulator.getTexts().register(TEXT_KEY, TEXT_DEFAULT);
                LOGGER.info("Olympus UI -> emulator_texts.{} added ({}); the command registers on the next boot.", TEXT_KEY, TEXT_DEFAULT);
            }

            if (!rowExists(connection, "SELECT 1 FROM `emulator_settings` WHERE `key` = ?", SEEDED_KEY)) {
                int opened;

                try (Statement statement = connection.createStatement()) {
                    opened = statement.executeUpdate("UPDATE `permissions` SET `" + COLUMN + "` = '1' WHERE `" + COLUMN + "` = '0'");
                }

                try (PreparedStatement insert = connection.prepareStatement("INSERT INTO `emulator_settings` (`key`, `value`) VALUES (?, ?)")) {
                    insert.setString(1, SEEDED_KEY);
                    insert.setString(2, "1");
                    insert.executeUpdate();
                }

                LOGGER.info("Olympus UI -> permissions.{} opened for {} rank(s).", COLUMN, opened);
                ranksChanged |= opened > 0;
            }

            if (ranksChanged) {
                Emulator.getGameEnvironment().getPermissionsManager().reload();
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare permissions.{}", COLUMN, e);
        }
    }

    private static boolean rowExists(Connection connection, String query, String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setString(1, key);

            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }
}
