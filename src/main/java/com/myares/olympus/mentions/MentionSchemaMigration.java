package com.myares.olympus.mentions;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * The mention system was ported from Polaris, whose CleanDB ships habbo_mentions and
 * the two users_settings toggles. A stock Arcturus database has neither, so create
 * them here rather than depend on the operator having imported the Polaris schema.
 */
public final class MentionSchemaMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(MentionSchemaMigration.class);

    public static final String TABLE = "habbo_mentions";
    public static final String SETTINGS_TABLE = "users_settings";
    public static final String[] SETTINGS_COLUMNS = {"mentions_enabled", "mass_mentions_enabled"};

    private MentionSchemaMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            if (!SchemaSupport.tableExists(connection, TABLE)) {
                statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                        + "`id` INT(11) NOT NULL AUTO_INCREMENT, "
                        + "`target_user_id` INT(11) NOT NULL, "
                        + "`sender_user_id` INT(11) NOT NULL, "
                        + "`sender_username` VARCHAR(64) NOT NULL DEFAULT '', "
                        + "`room_id` INT(11) NOT NULL DEFAULT 0, "
                        + "`room_name` VARCHAR(64) NOT NULL DEFAULT '', "
                        + "`message` VARCHAR(255) NOT NULL DEFAULT '', "
                        + "`mention_type` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '0 = direct (@nick), 1 = broadcast (@all/@friends/@room)', "
                        + "`timestamp` INT(11) NOT NULL DEFAULT 0, "
                        + "`read` TINYINT(1) NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (`id`), "
                        + "KEY `idx_target_id` (`target_user_id`, `id`), "
                        + "KEY `idx_target_unread` (`target_user_id`, `read`), "
                        + "KEY `idx_target_timestamp` (`target_user_id`, `timestamp`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
                LOGGER.info("Olympus UI -> table {} created.", TABLE);
            }

            for (String column : SETTINGS_COLUMNS) {
                if (SchemaSupport.columnExists(connection, SETTINGS_TABLE, column)) continue;

                statement.executeUpdate("ALTER TABLE `" + SETTINGS_TABLE + "` ADD COLUMN `" + column + "` ENUM('0','1') NOT NULL DEFAULT '1'");
                LOGGER.info("Olympus UI -> {}.{} added (mentions on for everyone).", SETTINGS_TABLE, column);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the mention tables", e);
        }
    }
}
