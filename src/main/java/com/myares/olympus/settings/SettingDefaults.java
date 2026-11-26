package com.myares.olympus.settings;

import com.eu.habbo.Emulator;
import com.eu.habbo.core.ConfigurationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;

/**
 * Seeds a missing {@code emulator_settings} row. The stock {@code ConfigurationManager.register}
 * inserts without a column list, which fails on databases whose table carries extra columns
 * (Polaris adds {@code comment}), so the key would be lost at the next restart.
 */
public final class SettingDefaults {
    private static final Logger LOGGER = LoggerFactory.getLogger(SettingDefaults.class);

    private SettingDefaults() {
    }

    public static void register(ConfigurationManager config, String key, String value) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (exists(connection, key)) {
                return;
            }
            try (PreparedStatement insert = connection.prepareStatement("INSERT INTO `emulator_settings` (`key`, `value`) VALUES (?, ?)")) {
                insert.setString(1, key);
                insert.setString(2, value);
                insert.executeUpdate();
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not seed {} in emulator_settings", key, e);
        }
        config.update(key, value);
    }

    /**
     * Writes the rows (created when missing) in one transaction and then the running configuration, so a database
     * error changes neither and reaches the caller.
     */
    public static void storeAll(ConfigurationManager config, Map<String, String> values) throws SQLException {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                for (Map.Entry<String, String> entry : values.entrySet()) {
                    write(connection, entry.getKey(), entry.getValue());
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        }

        for (Map.Entry<String, String> entry : values.entrySet()) {
            config.update(entry.getKey(), entry.getValue());
        }
    }

    private static void write(Connection connection, String key, String value) throws SQLException {
        String sql = exists(connection, key)
                ? "UPDATE `emulator_settings` SET `value` = ? WHERE `key` = ?"
                : "INSERT INTO `emulator_settings` (`value`, `key`) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            statement.setString(2, key);
            statement.executeUpdate();
        }
    }

    private static boolean exists(Connection connection, String key) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement("SELECT 1 FROM `emulator_settings` WHERE `key` = ?")) {
            select.setString(1, key);
            try (ResultSet set = select.executeQuery()) {
                return set.next();
            }
        }
    }
}
