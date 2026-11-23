package com.myares.olympus.permissions;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import com.myares.olympus.hotelview.HotelViewLanding;
import com.myares.olympus.nickicons.Prefixes;
import com.myares.olympus.wired.WiredAccess;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The hotel view editor, the Wired Creator Tools and the custom prefixes used to look at the rank
 * itself: rank id 7 and up, the rank named by olympus.wired.rank_name, the rank ids from
 * olympus.prefix.min.rank. Each is a permission column now. A column is seeded once, when it is
 * added, from the rule it replaces, so the upgrade neither takes access away nor hands it out;
 * the two settings are read here for that seed and nowhere else.
 */
public final class RankGatePermissionMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(RankGatePermissionMigration.class);

    public static final String[] COLUMNS = {HotelViewLanding.PERMISSION_EDIT, WiredAccess.PERMISSION_TOOLS, Prefixes.PERMISSION_CUSTOM};

    static final String WIRED_RANK_SETTING = "olympus.wired.rank_name";
    static final String DEFAULT_WIRED_RANK = "Founder";
    static final String PREFIX_MIN_RANK_SETTING = "olympus.prefix.min.rank";
    static final int DEFAULT_PREFIX_MIN_RANK = 1;
    static final int HOTELVIEW_MIN_RANK = 7;

    private RankGatePermissionMigration() {
    }

    public static void run() {
        boolean added = false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            for (String column : COLUMNS) {
                if (SchemaSupport.columnExists(connection, "permissions", column)) continue;

                Map<Integer, Boolean> grants = grants(connection, column);

                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("ALTER TABLE `permissions` ADD COLUMN `" + column + "` ENUM('0','1') NOT NULL DEFAULT '" + (openByDefault(column) ? '1' : '0') + "'");
                }

                int granted;

                try {
                    granted = seed(connection, column, grants);
                } catch (SQLException e) {
                    dropUnseeded(connection, column, e);
                    throw e;
                }

                LOGGER.info("Olympus UI -> permissions.{} added, granted to the {} rank(s) that had the feature.", column, granted);
                added = true;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not add the rank gate permissions", e);
        }

        // Outside the try: a column that failed must not keep the ones already added out of the running ranks.
        if (added) {
            Emulator.getGameEnvironment().getPermissionsManager().reload();
        }
    }

    /* Rank id -> whether it passed the old rule. Read before the column exists, so a failed read changes nothing. */
    private static Map<Integer, Boolean> grants(Connection connection, String column) throws SQLException {
        String toolsRank = legacySetting(connection, WIRED_RANK_SETTING, DEFAULT_WIRED_RANK);
        int prefixMinRank = parseInt(legacySetting(connection, PREFIX_MIN_RANK_SETTING, ""), DEFAULT_PREFIX_MIN_RANK);
        Map<Integer, Boolean> grants = new LinkedHashMap<>();

        try (Statement statement = connection.createStatement();
             ResultSet set = statement.executeQuery("SELECT `id`, `rank_name` FROM `permissions`")) {
            while (set.next()) {
                grants.put(set.getInt("id"), passedBefore(column, set.getInt("id"), set.getString("rank_name"), toolsRank, prefixMinRank));
            }
        }

        return grants;
    }

    private static int seed(Connection connection, String column, Map<Integer, Boolean> grants) throws SQLException {
        int granted = 0;

        try (PreparedStatement update = connection.prepareStatement("UPDATE `permissions` SET `" + column + "` = ? WHERE `id` = ?")) {
            for (Map.Entry<Integer, Boolean> rank : grants.entrySet()) {
                update.setString(1, rank.getValue() ? "1" : "0");
                update.setInt(2, rank.getKey());
                update.executeUpdate();

                if (rank.getValue()) granted++;
            }
        }

        return granted;
    }

    /* The column is the only record that the seed ran: without it the next boot starts over instead of leaving the ranks unseeded. */
    private static void dropUnseeded(Connection connection, String column, SQLException cause) {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE `permissions` DROP COLUMN `" + column + "`");
        } catch (SQLException e) {
            cause.addSuppressed(e);
            LOGGER.error("Olympus UI -> permissions.{} was added but not seeded and could not be dropped: set it by hand.", column);
        }
    }

    /* Custom prefixes are a player feature: a rank created later gets them unless the hotel closes them. */
    static boolean openByDefault(String column) {
        return Prefixes.PERMISSION_CUSTOM.equals(column);
    }

    /* Whether a rank passed the check the column replaces. */
    static boolean passedBefore(String column, int rankId, String rankName, String toolsRank, int prefixMinRank) {
        boolean toolsRankHolder = rankName != null && toolsRank != null && rankName.trim().equalsIgnoreCase(toolsRank.trim());

        switch (column) {
            case HotelViewLanding.PERMISSION_EDIT:
                return rankId >= HOTELVIEW_MIN_RANK || toolsRankHolder;
            case WiredAccess.PERMISSION_TOOLS:
                return toolsRankHolder;
            case Prefixes.PERMISSION_CUSTOM:
                return rankId >= prefixMinRank;
            default:
                return false;
        }
    }

    static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /* Straight from the table: neither key is registered any more, and ConfigurationManager logs an error for a key it does not know. */
    private static String legacySetting(Connection connection, String key, String fallback) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT `value` FROM `emulator_settings` WHERE `key` = ?")) {
            statement.setString(1, key);

            try (ResultSet set = statement.executeQuery()) {
                String value = set.next() ? set.getString("value") : null;

                return value == null ? fallback : value;
            }
        }
    }
}
