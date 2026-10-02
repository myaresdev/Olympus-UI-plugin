package com.myares.olympus.look;

import com.eu.habbo.Emulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Layered looks repeat a set type inside the figure string (ch-1-1.ch-2-2), so a
 * look can outgrow the stock varchar(256). Widen the columns once, only when the
 * database still carries the stock size.
 */
public final class LookColumnMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(LookColumnMigration.class);

    public static final int LOOK_LENGTH = 512;

    private static final String[][] LOOK_COLUMNS = {
            {"users", "look"},
            {"users_wardrobe", "look"},
    };

    private LookColumnMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            for (String[] column : LOOK_COLUMNS) {
                ensureLength(connection, column[0], column[1]);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not check look columns", e);
        }
    }

    private static void ensureLength(Connection connection, String table, String column) throws SQLException {
        int current = currentLength(connection, table, column);

        if (current < 0) {
            LOGGER.warn("Olympus UI -> column {}.{} not found, skipped.", table, column);
            return;
        }

        if (current >= LOOK_LENGTH) {
            return;
        }

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE `" + table + "` MODIFY `" + column + "` VARCHAR(" + LOOK_LENGTH + ") NOT NULL");
        }

        LOGGER.info("Olympus UI -> {}.{} widened from varchar({}) to varchar({}) for layered looks.", table, column, current, LOOK_LENGTH);
    }

    private static int currentLength(Connection connection, String table, String column) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT CHARACTER_MAXIMUM_LENGTH FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?")) {
            statement.setString(1, table);
            statement.setString(2, column);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) {
                    return -1;
                }

                return set.getInt(1);
            }
        }
    }
}
