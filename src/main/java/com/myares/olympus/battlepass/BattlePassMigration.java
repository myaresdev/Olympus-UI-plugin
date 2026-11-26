package com.myares.olympus.battlepass;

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
 * Creates the Battle Pass tables, upgrades the ones of an older install and adds the
 * acc_battlepass_manage permission. The first season is seeded when none exists, so a
 * fresh hotel has something to show without touching the database by hand.
 */
public final class BattlePassMigration {
    public static final String SEASONS_TABLE = "olympus_battlepass_seasons";
    public static final String TIERS_TABLE = "olympus_battlepass_tiers";
    public static final String TASKS_TABLE = "olympus_battlepass_tasks";
    public static final String[] TABLES = {
            SEASONS_TABLE, TIERS_TABLE, "olympus_battlepass_progress", "olympus_battlepass_claims",
            TASKS_TABLE, "olympus_battlepass_task_levels", "olympus_battlepass_task_progress"};
    public static final String SEASON_DESCRIPTION_COLUMN = "description";
    public static final String TIER_PREMIUM_COLUMN = "premium";

    private static final Logger LOGGER = LoggerFactory.getLogger(BattlePassMigration.class);

    private static final int SEASON_DAYS = 60;
    private static final int TIER_COUNT = 20;
    private static final int XP_PER_TIER = 400;

    /* type, title, description, then goal and points of each level. */
    private static final Object[][] DEFAULT_TASKS = {
            {BattlePassTask.VISIT_ROOMS, "Esplora l'hotel", "Entra in stanze diverse.", 1, 50, 5, 100, 20, 150},
            {BattlePassTask.CHAT, "Fatti sentire", "Scrivi in chat nelle stanze.", 10, 50, 50, 100, 200, 150},
            {BattlePassTask.DANCE, "Scendi in pista", "Balla in una stanza.", 1, 50, 5, 100, 15, 150},
            {BattlePassTask.WAVE, "Saluta tutti", "Saluta chi incontri nelle stanze.", 1, 50, 5, 100, 15, 150},
            {BattlePassTask.RESPECT, "Dai rispetto", "Dai rispetto agli altri utenti.", 1, 50, 3, 100, 10, 150},
            {BattlePassTask.PURCHASE, "Fai acquisti", "Compra qualcosa dal catalogo.", 1, 50, 5, 100, 15, 150}};

    private BattlePassMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            boolean tasksCreated = !SchemaSupport.tableExists(connection, TASKS_TABLE);

            createTables(connection);
            seedSettings(connection);
            // Before the table upgrade: a failure there must not leave the hotel without the permission column.
            addPermission(connection);

            boolean premiumAdded = upgradeTables(connection);

            if (!hasSeason(connection)) {
                seedFirstSeason(connection);
                return;
            }

            /* An install that predates the premium track and the tasks gets a starting set once;
               from then on the editor owns them, an emptied list included. */
            for (int seasonId : seasonIds(connection)) {
                if (premiumAdded) seedPremiumTiers(connection, seasonId);
                if (tasksCreated) seedTasks(connection, seasonId);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the Battle Pass tables", e);
        }
    }

    private static void createTables(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + SEASONS_TABLE + "` ("
                    + "`id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                    + "`name` VARCHAR(64) NOT NULL, "
                    + "`description` VARCHAR(255) NOT NULL DEFAULT '', "
                    + "`starts_at` INT NOT NULL, "
                    + "`ends_at` INT NOT NULL)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + TIERS_TABLE + "` ("
                    + "`id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                    + "`season_id` INT NOT NULL, "
                    + "`level` INT NOT NULL, "
                    + "`premium` TINYINT(1) NOT NULL DEFAULT 0, "
                    + "`xp_required` INT NOT NULL, "
                    + "`reward_type` VARCHAR(16) NOT NULL, "
                    + "`amount` INT NOT NULL DEFAULT 0, "
                    + "`points_type` INT NOT NULL DEFAULT 0, "
                    + "`data` VARCHAR(64) NOT NULL DEFAULT '', "
                    + "UNIQUE KEY `season_level_track` (`season_id`, `level`, `premium`))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `olympus_battlepass_progress` ("
                    + "`user_id` INT NOT NULL, "
                    + "`season_id` INT NOT NULL, "
                    + "`login_days` INT NOT NULL DEFAULT 0, "
                    + "`last_login_day` INT NOT NULL DEFAULT 0, "
                    + "`online_seconds` INT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (`user_id`, `season_id`))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `olympus_battlepass_claims` ("
                    + "`user_id` INT NOT NULL, "
                    + "`tier_id` INT NOT NULL, "
                    + "`claimed_at` INT NOT NULL, "
                    + "PRIMARY KEY (`user_id`, `tier_id`))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + TASKS_TABLE + "` ("
                    + "`id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                    + "`season_id` INT NOT NULL, "
                    + "`type` VARCHAR(16) NOT NULL, "
                    + "`title` VARCHAR(64) NOT NULL, "
                    + "`description` VARCHAR(255) NOT NULL DEFAULT '', "
                    + "`sort_order` INT NOT NULL DEFAULT 0, "
                    + "KEY `season` (`season_id`))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `olympus_battlepass_task_levels` ("
                    + "`task_id` INT NOT NULL, "
                    + "`goal` INT NOT NULL, "
                    + "`points` INT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (`task_id`, `goal`))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `olympus_battlepass_task_progress` ("
                    + "`user_id` INT NOT NULL, "
                    + "`task_id` INT NOT NULL, "
                    + "`progress` INT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (`user_id`, `task_id`))");
        }
    }

    /* Returns true when the tiers table just gained its premium track. */
    private static boolean upgradeTables(Connection connection) throws SQLException {
        boolean premiumAdded = false;

        try (Statement statement = connection.createStatement()) {
            if (!SchemaSupport.columnExists(connection, SEASONS_TABLE, SEASON_DESCRIPTION_COLUMN)) {
                statement.executeUpdate("ALTER TABLE `" + SEASONS_TABLE + "` ADD COLUMN `" + SEASON_DESCRIPTION_COLUMN + "` VARCHAR(255) NOT NULL DEFAULT '' AFTER `name`");
            }

            if (!SchemaSupport.columnExists(connection, TIERS_TABLE, TIER_PREMIUM_COLUMN)) {
                /* One statement: the old key allowed a single reward per level, and a table left
                   with the column but the old key would refuse every premium tier. */
                statement.executeUpdate("ALTER TABLE `" + TIERS_TABLE + "` "
                        + "ADD COLUMN `" + TIER_PREMIUM_COLUMN + "` TINYINT(1) NOT NULL DEFAULT 0 AFTER `level`, "
                        + "DROP INDEX `season_level`, "
                        + "ADD UNIQUE KEY `season_level_track` (`season_id`, `level`, `premium`)");
                premiumAdded = true;
            }
        }

        return premiumAdded;
    }

    /* ConfigurationManager logs an error on every missing key, so the defaults live in the table.
       Checked key by key: batched INSERT IGNORE counts come back as SUCCESS_NO_INFO on MariaDB,
       which once left the keys in the table but never reloaded into the running config. */
    private static void seedSettings(Connection connection) throws SQLException {
        boolean added = false;

        added |= seedSetting(connection, BattlePassManager.CONFIG_XP_PER_LOGIN, BattlePassManager.DEFAULT_XP_PER_LOGIN);
        added |= seedSetting(connection, BattlePassManager.CONFIG_XP_PER_HOUR, BattlePassManager.DEFAULT_XP_PER_HOUR);

        if (added) {
            Emulator.getConfig().reload();
            LOGGER.info("Olympus UI -> Battle Pass XP settings added to emulator_settings.");
        }
    }

    private static boolean seedSetting(Connection connection, String key, int value) throws SQLException {
        try (PreparedStatement exists = connection.prepareStatement("SELECT 1 FROM `emulator_settings` WHERE `key` = ?")) {
            exists.setString(1, key);

            try (ResultSet set = exists.executeQuery()) {
                if (set.next()) return false;
            }
        }

        try (PreparedStatement insert = connection.prepareStatement("INSERT INTO `emulator_settings` (`key`, `value`) VALUES (?, ?)")) {
            insert.setString(1, key);
            insert.setString(2, String.valueOf(value));
            return insert.executeUpdate() == 1;
        }
    }

    /* No rank gets it here: who may rewrite the hotel's rewards is the owner's call. */
    private static void addPermission(Connection connection) throws SQLException {
        if (SchemaSupport.columnExists(connection, "permissions", BattlePassManager.PERMISSION_MANAGE)) return;

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE `permissions` ADD COLUMN `" + BattlePassManager.PERMISSION_MANAGE + "` ENUM('0','1') NOT NULL DEFAULT '0'");
        }

        Emulator.getGameEnvironment().getPermissionsManager().reload();
        LOGGER.info("Olympus UI -> permissions.{} added: give it to the ranks that may edit the Battle Pass.", BattlePassManager.PERMISSION_MANAGE);
    }

    private static boolean hasSeason(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet set = statement.executeQuery("SELECT 1 FROM `" + SEASONS_TABLE + "` LIMIT 1")) {
            return set.next();
        }
    }

    private static List<Integer> seasonIds(Connection connection) throws SQLException {
        List<Integer> ids = new ArrayList<>();

        try (Statement statement = connection.createStatement();
             ResultSet set = statement.executeQuery("SELECT `id` FROM `" + SEASONS_TABLE + "`")) {
            while (set.next()) ids.add(set.getInt("id"));
        }

        return ids;
    }

    /* The currency of the diamond rewards: the hotel's seasonal one. */
    private static int diamondsType() {
        return Emulator.getConfig().getInt("seasonal.primary.type", 5);
    }

    private static void seedFirstSeason(Connection connection) throws SQLException {
        int now = Emulator.getIntUnixTimestamp();
        int seasonId;

        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO `" + SEASONS_TABLE + "` (`name`, `description`, `starts_at`, `ends_at`) VALUES (?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, "Stagione 1");
            statement.setString(2, "Completa i compiti, raccogli punti e riscatta i premi della stagione.");
            statement.setInt(3, now);
            statement.setInt(4, now + SEASON_DAYS * 86400);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) return;
                seasonId = keys.getInt(1);
            }
        }

        int diamondsType = diamondsType();

        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO `" + TIERS_TABLE + "` (`season_id`, `level`, `xp_required`, `reward_type`, `amount`, `points_type`, `data`) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            for (int level = 1; level <= TIER_COUNT; level++) {
                statement.setInt(1, seasonId);
                statement.setInt(2, level);
                statement.setInt(3, level * XP_PER_TIER);
                statement.setInt(6, 0);
                statement.setString(7, "");

                if (level % 10 == 0) {
                    statement.setString(4, BattlePassTier.REWARD_BADGE);
                    statement.setInt(5, 1);
                    statement.setString(7, level == 10 ? "ACH_AllTimeHotelPresence10" : "ACH_AllTimeHotelPresence20");
                } else if (level % 3 == 0) {
                    statement.setString(4, BattlePassTier.REWARD_POINTS);
                    statement.setInt(5, level * 2);
                    statement.setInt(6, diamondsType);
                } else if (level % 3 == 1) {
                    statement.setString(4, BattlePassTier.REWARD_CREDITS);
                    statement.setInt(5, level * 100);
                } else {
                    statement.setString(4, BattlePassTier.REWARD_PIXELS);
                    statement.setInt(5, level * 250);
                }

                statement.addBatch();
            }

            statement.executeBatch();
        }

        seedPremiumTiers(connection, seasonId);
        seedTasks(connection, seasonId);

        LOGGER.info("Olympus UI -> Battle Pass season {} seeded with {} tiers over {} days.", seasonId, TIER_COUNT, SEASON_DAYS);
    }

    /* One extra reward beside each free one, at the same threshold. */
    private static void seedPremiumTiers(Connection connection, int seasonId) throws SQLException {
        List<int[]> free = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT `level`, `xp_required` FROM `" + TIERS_TABLE + "` WHERE `season_id` = ? AND `premium` = 0 ORDER BY `level` ASC")) {
            statement.setInt(1, seasonId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) free.add(new int[]{set.getInt("level"), set.getInt("xp_required")});
            }
        }

        if (free.isEmpty()) return;

        int diamondsType = diamondsType();

        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT IGNORE INTO `" + TIERS_TABLE + "` (`season_id`, `level`, `premium`, `xp_required`, `reward_type`, `amount`, `points_type`, `data`) VALUES (?, ?, 1, ?, ?, ?, ?, '')")) {
            for (int[] tier : free) {
                int level = tier[0];
                boolean diamonds = level % 2 == 0;

                statement.setInt(1, seasonId);
                statement.setInt(2, level);
                statement.setInt(3, tier[1]);
                statement.setString(4, diamonds ? BattlePassTier.REWARD_POINTS : BattlePassTier.REWARD_CREDITS);
                statement.setInt(5, diamonds ? level : level * 50);
                statement.setInt(6, diamonds ? diamondsType : 0);
                statement.executeUpdate();
            }
        }

        LOGGER.info("Olympus UI -> Battle Pass season {} got {} premium rewards.", seasonId, free.size());
    }

    private static void seedTasks(Connection connection, int seasonId) throws SQLException {
        try (PreparedStatement task = connection.prepareStatement(
                "INSERT INTO `" + TASKS_TABLE + "` (`season_id`, `type`, `title`, `description`, `sort_order`) VALUES (?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
             PreparedStatement level = connection.prepareStatement(
                     "INSERT INTO `olympus_battlepass_task_levels` (`task_id`, `goal`, `points`) VALUES (?, ?, ?)")) {
            for (int order = 0; order < DEFAULT_TASKS.length; order++) {
                Object[] row = DEFAULT_TASKS[order];

                task.setInt(1, seasonId);
                task.setString(2, (String) row[0]);
                task.setString(3, (String) row[1]);
                task.setString(4, (String) row[2]);
                task.setInt(5, order);
                task.executeUpdate();

                int taskId;

                try (ResultSet keys = task.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("no generated key for a Battle Pass task");

                    taskId = keys.getInt(1);
                }

                for (int i = 3; i + 1 < row.length; i += 2) {
                    level.setInt(1, taskId);
                    level.setInt(2, (Integer) row[i]);
                    level.setInt(3, (Integer) row[i + 1]);
                    level.executeUpdate();
                }
            }
        }

        LOGGER.info("Olympus UI -> Battle Pass season {} got {} starting tasks.", seasonId, DEFAULT_TASKS.length);
    }
}
