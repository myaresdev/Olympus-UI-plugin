package com.myares.olympus.hotlooks;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Ready-made outfits of the avatar editor "Hot looks" tab (packet 9360 both ways). Rows live in
 * {@code olympus_hot_looks}; the first boot seeds a handful per gender so the tab is never empty.
 */
public final class HotLooks {
    private static final Logger LOGGER = LoggerFactory.getLogger(HotLooks.class);

    public static final int GET_HOT_LOOKS = 9360;
    public static final int HOT_LOOKS = 9360;

    public static final String TABLE = "olympus_hot_looks";
    static final int MAX_COUNT = 50;

    private static final String[][] SEED = {
            {"M", "hr-100-61.hd-180-1.ch-210-66.lg-270-82.sh-290-80"},
            {"M", "hr-115-42.hd-190-2.ch-215-62.lg-285-91.sh-305-62"},
            {"M", "hr-125-31.hd-185-1.ch-255-92.lg-280-82.sh-295-64"},
            {"M", "hr-155-45.hd-180-3.ch-235-66.lg-275-82.sh-300-62"},
            {"F", "hr-515-45.hd-600-1.ch-635-70.lg-700-82.sh-725-80"},
            {"F", "hr-540-42.hd-605-2.ch-665-92.lg-715-91.sh-730-62"},
            {"F", "hr-545-31.hd-600-3.ch-660-66.lg-720-82.sh-735-64"},
            {"F", "hr-500-61.hd-610-1.ch-630-62.lg-710-82.sh-740-62"}
    };

    public static final class Look {
        public final String gender;
        public final String figure;

        public Look(String gender, String figure) {
            this.gender = gender;
            this.figure = figure;
        }
    }

    private HotLooks() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                        + "`id` INT(11) NOT NULL AUTO_INCREMENT, "
                        + "`gender` ENUM('M','F') NOT NULL, "
                        + "`figure` VARCHAR(255) NOT NULL, "
                        + "`sort_order` INT(11) NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (`id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO `" + TABLE + "` (`gender`, `figure`, `sort_order`) VALUES (?, ?, ?)")) {
                for (int i = 0; i < SEED.length; i++) {
                    statement.setString(1, SEED[i][0]);
                    statement.setString(2, SEED[i][1]);
                    statement.setInt(3, i);
                    statement.addBatch();
                }
                statement.executeBatch();
            }
            LOGGER.info("Olympus UI -> table {} created with {} looks.", TABLE, SEED.length);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create " + TABLE, e);
        }
    }

    /* The client asks for `count` looks; the bound keeps a hostile client from draining the table. */
    public static int clampCount(int requested) {
        if (requested <= 0) return 20;
        return Math.min(requested, MAX_COUNT);
    }

    public static List<Look> forGender(String gender, int count) {
        List<Look> looks = new ArrayList<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT `gender`, `figure` FROM `" + TABLE + "` WHERE `gender` = ? ORDER BY `sort_order`, `id` LIMIT ?")) {
            statement.setString(1, "F".equalsIgnoreCase(gender) ? "F" : "M");
            statement.setInt(2, clampCount(count));

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    looks.add(new Look(set.getString("gender"), set.getString("figure")));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read " + TABLE, e);
        }

        return looks;
    }
}
