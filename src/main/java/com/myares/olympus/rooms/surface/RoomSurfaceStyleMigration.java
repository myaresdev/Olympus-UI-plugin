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
    public static final String BACKGROUND_COLOR = "background_color";

    private static final String BACKGROUND_COLOR_DEFINITION =
            "`" + BACKGROUND_COLOR + "` INT(11) NOT NULL DEFAULT -1 COMMENT '0xRRGGBB, -1 = stock black'";

    private RoomSurfaceStyleMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            if (SchemaSupport.tableExists(connection, TABLE)) {
                if (SchemaSupport.columnExists(connection, TABLE, BACKGROUND_COLOR)) return;

                statement.executeUpdate("ALTER TABLE `" + TABLE + "` ADD COLUMN " + BACKGROUND_COLOR_DEFINITION + " AFTER `wall_tint`");
                LOGGER.info("Olympus UI -> column {}.{} added.", TABLE, BACKGROUND_COLOR);
                return;
            }

            statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                    + "`room_id` INT(11) NOT NULL, "
                    + "`floor_alpha` TINYINT(3) UNSIGNED NOT NULL DEFAULT 100 COMMENT 'percent 0..100', "
                    + "`floor_tint` INT(11) NOT NULL DEFAULT -1 COMMENT '0xRRGGBB, -1 = none', "
                    + "`wall_alpha` TINYINT(3) UNSIGNED NOT NULL DEFAULT 100 COMMENT 'percent 0..100', "
                    + "`wall_tint` INT(11) NOT NULL DEFAULT -1 COMMENT '0xRRGGBB, -1 = none', "
                    + BACKGROUND_COLOR_DEFINITION + ", "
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
