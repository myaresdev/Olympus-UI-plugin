package com.myares.olympus.rooms.surface;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class RoomSurfaceStyleMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(RoomSurfaceStyleMigration.class);

    public static final String TABLE = "olympus_room_surface_style";

    private RoomSurfaceStyleMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                    + "`room_id` INT(11) NOT NULL, "
                    + "`floor_alpha` TINYINT(3) UNSIGNED NOT NULL DEFAULT 100 COMMENT 'percent 0..100', "
                    + "`floor_tint` INT(11) NOT NULL DEFAULT -1 COMMENT '0xRRGGBB, -1 = none', "
                    + "`wall_alpha` TINYINT(3) UNSIGNED NOT NULL DEFAULT 100 COMMENT 'percent 0..100', "
                    + "`wall_tint` INT(11) NOT NULL DEFAULT -1 COMMENT '0xRRGGBB, -1 = none', "
                    + "`updated_by` INT(11) NOT NULL DEFAULT 0, "
                    + "`updated_at` INT(11) NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (`room_id`)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
            LOGGER.info("Olympus UI -> table {} created.", TABLE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the room surface style table", e);
        }
    }
}
