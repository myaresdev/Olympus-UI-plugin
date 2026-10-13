package com.myares.olympus.permissions;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Olympus-UI shows the housekeeping button only to ranks whose permission map carries
 * acc_housekeeping = 1. Stock Arcturus has no such column, so add it disabled for
 * every rank: Rank.load() picks up any acc_* column, and a hotel can enable it
 * per rank once a housekeeping backend exists.
 */
public final class HousekeepingPermissionMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(HousekeepingPermissionMigration.class);

    public static final String COLUMN = "acc_housekeeping";

    private HousekeepingPermissionMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (SchemaSupport.columnExists(connection, "permissions", COLUMN)) {
                return;
            }

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("ALTER TABLE `permissions` ADD COLUMN `" + COLUMN + "` ENUM('0','1') NOT NULL DEFAULT '0'");
            }

            LOGGER.info("Olympus UI -> permissions.{} added (disabled for every rank).", COLUMN);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not check permissions.{}", COLUMN, e);
        }
    }
}
