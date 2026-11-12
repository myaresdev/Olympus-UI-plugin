package com.myares.olympus.rooms.ambient;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class RoomAmbientMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(RoomAmbientMigration.class);

    public static final String TABLE = "olympus_room_ambient";

    private RoomAmbientMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                    + "`room_id` INT(11) NOT NULL, "
                    + "`enabled` TINYINT(1) NOT NULL DEFAULT 0, "
                    + "`mode` TINYINT(3) UNSIGNED NOT NULL DEFAULT 0 COMMENT '0 = fixed grade, 1 = day cycle', "
                    + "`color` INT(11) NOT NULL DEFAULT 16777215 COMMENT 'fixed grade, 0xRRGGBB multiplier', "
                    + "`brightness` SMALLINT(5) UNSIGNED NOT NULL DEFAULT 100 COMMENT 'fixed grade, percent', "
                    + "`saturation` SMALLINT(5) UNSIGNED NOT NULL DEFAULT 100 COMMENT 'fixed grade, percent', "
                    + "`contrast` SMALLINT(5) UNSIGNED NOT NULL DEFAULT 100 COMMENT 'fixed grade, percent', "
                    + "`keyframes` VARCHAR(512) NOT NULL DEFAULT '' COMMENT 'minute:color:brightness:saturation:contrast;...', "
                    + "`updated_by` INT(11) NOT NULL DEFAULT 0, "
                    + "`updated_at` INT(11) NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (`room_id`)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
            LOGGER.info("Olympus UI -> table {} created.", TABLE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the room ambient table", e);
        }
    }
}
