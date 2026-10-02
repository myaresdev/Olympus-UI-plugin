package com.myares.olympus.mentions;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Polaris gates @all and @friends behind acc_mention_everyone / acc_mention_friends.
 * The schema shipped with its CleanDB only has the older acc_mention column, so add
 * the two, seeded from it, and reload the ranks so they apply without a restart.
 */
public final class MentionPermissionMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(MentionPermissionMigration.class);

    private static final String SEED_COLUMN = "acc_mention";

    private MentionPermissionMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            boolean added = false;

            for (String column : new String[]{MentionManager.PERMISSION_EVERYONE, MentionManager.PERMISSION_FRIENDS}) {
                if (SchemaSupport.columnExists(connection, "permissions", column)) continue;

                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("ALTER TABLE `permissions` ADD COLUMN `" + column + "` ENUM('0','1') NOT NULL DEFAULT '0'");

                    if (SchemaSupport.columnExists(connection, "permissions", SEED_COLUMN)) {
                        statement.executeUpdate("UPDATE `permissions` SET `" + column + "` = '1' WHERE `" + SEED_COLUMN + "` <> '0'");
                    }
                }

                LOGGER.info("Olympus UI -> permissions.{} added, seeded from {}.", column, SEED_COLUMN);
                added = true;
            }

            if (added) {
                Emulator.getGameEnvironment().getPermissionsManager().reload();
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not add the mention permissions", e);
        }
    }
}
