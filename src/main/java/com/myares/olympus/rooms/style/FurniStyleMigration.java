package com.myares.olympus.rooms.style;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class FurniStyleMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(FurniStyleMigration.class);

    public static final String TABLE = "olympus_furni_style";

    private FurniStyleMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                    + "`item_id` INT(11) NOT NULL, "
                    + "`alpha` TINYINT(3) UNSIGNED NOT NULL DEFAULT 100 COMMENT 'percent 0..100', "
                    + "`scale` SMALLINT(5) UNSIGNED NOT NULL DEFAULT 100 COMMENT 'percent', "
                    + "`offset_x` TINYINT(3) NOT NULL DEFAULT 0 COMMENT 'percent of a tile, -99..99', "
                    + "`offset_y` TINYINT(3) NOT NULL DEFAULT 0 COMMENT 'percent of a tile, -99..99', "
                    + "`tint` INT(11) NOT NULL DEFAULT -1 COMMENT '0xRRGGBB, -1 = none', "
                    + "`updated_by` INT(11) NOT NULL DEFAULT 0, "
                    + "`updated_at` INT(11) NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (`item_id`)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
            LOGGER.info("Olympus UI -> table {} created.", TABLE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the furni style table", e);
        }
    }
}
