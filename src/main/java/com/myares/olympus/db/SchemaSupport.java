package com.myares.olympus.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * information_schema lookups shared by the plugin's migrations, so every feature
 * that needs its own table or column can create it on first boot instead of
 * assuming the database already carries it.
 */
public final class SchemaSupport {
    private SchemaSupport() {
    }

    public static boolean tableExists(Connection connection, String table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?")) {
            statement.setString(1, table);

            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }

    public static boolean columnExists(Connection connection, String table, String column) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?")) {
            statement.setString(1, table);
            statement.setString(2, column);

            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }
}
