package com.myares.olympus.battlepass;

import com.eu.habbo.Emulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Seasons with their tiers and tasks: what the pass reads and what the editor writes. */
final class BattlePassStore {
    private static final Logger LOGGER = LoggerFactory.getLogger(BattlePassStore.class);

    private static final String SEASON_COLUMNS = "`id`, `name`, `description`, `starts_at`, `ends_at`";

    private BattlePassStore() {
    }

    static BattlePassSeason activeSeason(int now) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT " + SEASON_COLUMNS + " FROM `olympus_battlepass_seasons` WHERE `starts_at` <= ? AND `ends_at` > ? ORDER BY `starts_at` DESC LIMIT 1")) {
            statement.setInt(1, now);
            statement.setInt(2, now);

            List<BattlePassSeason> seasons = readSeasons(connection, statement);

            return seasons.isEmpty() ? null : seasons.get(0);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the Battle Pass season", e);
            return null;
        }
    }

    static List<BattlePassSeason> allSeasons() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT " + SEASON_COLUMNS + " FROM `olympus_battlepass_seasons` ORDER BY `starts_at` DESC, `id` DESC")) {
            return readSeasons(connection, statement);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the Battle Pass seasons", e);
            return new ArrayList<>();
        }
    }

    private static List<BattlePassSeason> readSeasons(Connection connection, PreparedStatement statement) throws SQLException {
        List<SeasonRow> rows = new ArrayList<>();

        try (ResultSet set = statement.executeQuery()) {
            while (set.next()) {
                rows.add(new SeasonRow(set.getInt("id"), set.getString("name"), set.getString("description"), set.getInt("starts_at"), set.getInt("ends_at")));
            }
        }

        List<BattlePassSeason> seasons = new ArrayList<>();

        for (SeasonRow row : rows) {
            seasons.add(new BattlePassSeason(row.id, row.name, row.description, row.startsAt, row.endsAt, loadTiers(connection, row.id), loadTasks(connection, row.id)));
        }

        return seasons;
    }

    /* A season row, held until its result set is closed: the tiers and tasks are read on the same connection. */
    private static final class SeasonRow {
        final int id;
        final String name;
        final String description;
        final int startsAt;
        final int endsAt;

        SeasonRow(int id, String name, String description, int startsAt, int endsAt) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.startsAt = startsAt;
            this.endsAt = endsAt;
        }
    }

    private static List<BattlePassTier> loadTiers(Connection connection, int seasonId) throws SQLException {
        List<BattlePassTier> tiers = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT `id`, `level`, `premium`, `xp_required`, `reward_type`, `amount`, `points_type`, `data` FROM `olympus_battlepass_tiers` WHERE `season_id` = ? ORDER BY `level` ASC, `premium` ASC")) {
            statement.setInt(1, seasonId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    tiers.add(new BattlePassTier(set.getInt("id"), set.getInt("level"), set.getBoolean("premium"), set.getInt("xp_required"), set.getString("reward_type"), set.getInt("amount"), set.getInt("points_type"), set.getString("data")));
                }
            }
        }

        return tiers;
    }

    private static List<BattlePassTask> loadTasks(Connection connection, int seasonId) throws SQLException {
        Map<Integer, List<BattlePassTask.Level>> levels = new HashMap<>();

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT l.`task_id`, l.`goal`, l.`points` FROM `olympus_battlepass_task_levels` l JOIN `olympus_battlepass_tasks` t ON t.`id` = l.`task_id` WHERE t.`season_id` = ?")) {
            statement.setInt(1, seasonId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    levels.computeIfAbsent(set.getInt("task_id"), id -> new ArrayList<>()).add(new BattlePassTask.Level(set.getInt("goal"), set.getInt("points")));
                }
            }
        }

        List<BattlePassTask> tasks = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT `id`, `type`, `title`, `description` FROM `olympus_battlepass_tasks` WHERE `season_id` = ? ORDER BY `sort_order` ASC, `id` ASC")) {
            statement.setInt(1, seasonId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    int id = set.getInt("id");
                    List<BattlePassTask.Level> own = levels.get(id);

                    tasks.add(new BattlePassTask(id, set.getString("type"), set.getString("title"), set.getString("description"), own == null ? new ArrayList<>() : own));
                }
            }
        }

        return tasks;
    }

    /** Returns the season id, or 0 when nothing was stored. */
    static int saveSeason(BattlePassEdits.Season edit) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (edit.id > 0) {
                if (!seasonExists(connection, edit.id)) return 0;

                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE `olympus_battlepass_seasons` SET `name` = ?, `description` = ?, `starts_at` = ?, `ends_at` = ? WHERE `id` = ?")) {
                    statement.setString(1, edit.name);
                    statement.setString(2, edit.description);
                    statement.setInt(3, edit.startsAt);
                    statement.setInt(4, edit.endsAt);
                    statement.setInt(5, edit.id);
                    statement.executeUpdate();
                }

                return edit.id;
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO `olympus_battlepass_seasons` (`name`, `description`, `starts_at`, `ends_at`) VALUES (?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, edit.name);
                statement.setString(2, edit.description);
                statement.setInt(3, edit.startsAt);
                statement.setInt(4, edit.endsAt);
                statement.executeUpdate();

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    return keys.next() ? keys.getInt(1) : 0;
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save Battle Pass season {}", edit.id, e);
            return 0;
        }
    }

    /** Replaces the season's tiers with the list: known ids are updated, the rest inserted, missing ones removed with their claims. */
    static boolean saveTiers(int seasonId, List<BattlePassEdits.Tier> edits) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (!seasonExists(connection, seasonId)) return false;

            connection.setAutoCommit(false);

            try {
                writeTiers(connection, seasonId, edits);
                connection.commit();
                return true;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save the Battle Pass tiers of season {}", seasonId, e);
            return false;
        }
    }

    private static void writeTiers(Connection connection, int seasonId, List<BattlePassEdits.Tier> edits) throws SQLException {
        /* Parks every level on a unique negative value: two tiers can then swap levels without
           tripping the (season, level, track) key, and whatever stays negative was not in the list. */
        try (PreparedStatement statement = connection.prepareStatement("UPDATE `olympus_battlepass_tiers` SET `level` = -`id` WHERE `season_id` = ?")) {
            statement.setInt(1, seasonId);
            statement.executeUpdate();
        }

        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE `olympus_battlepass_tiers` SET `level` = ?, `premium` = ?, `xp_required` = ?, `reward_type` = ?, `amount` = ?, `points_type` = ?, `data` = ? WHERE `id` = ? AND `season_id` = ?");
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO `olympus_battlepass_tiers` (`level`, `premium`, `xp_required`, `reward_type`, `amount`, `points_type`, `data`, `season_id`) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (BattlePassEdits.Tier edit : edits) {
                boolean updated = false;

                if (edit.id > 0) {
                    bindTier(update, edit);
                    update.setInt(8, edit.id);
                    update.setInt(9, seasonId);
                    updated = update.executeUpdate() > 0;
                }

                if (!updated) {
                    bindTier(insert, edit);
                    insert.setInt(8, seasonId);
                    insert.executeUpdate();
                }
            }
        }

        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE c FROM `olympus_battlepass_claims` c JOIN `olympus_battlepass_tiers` t ON t.`id` = c.`tier_id` WHERE t.`season_id` = ? AND t.`level` < 0")) {
            statement.setInt(1, seasonId);
            statement.executeUpdate();
        }

        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `olympus_battlepass_tiers` WHERE `season_id` = ? AND `level` < 0")) {
            statement.setInt(1, seasonId);
            statement.executeUpdate();
        }
    }

    private static void bindTier(PreparedStatement statement, BattlePassEdits.Tier edit) throws SQLException {
        statement.setInt(1, edit.level);
        statement.setBoolean(2, edit.premium);
        statement.setInt(3, edit.xpRequired);
        statement.setString(4, edit.rewardType);
        statement.setInt(5, edit.amount);
        statement.setInt(6, edit.pointsType);
        statement.setString(7, edit.data);
    }

    /** Replaces the season's tasks with the list, in list order; a removed task takes its progress with it. */
    static boolean saveTasks(int seasonId, List<BattlePassEdits.Task> edits) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (!seasonExists(connection, seasonId)) return false;

            connection.setAutoCommit(false);

            try {
                writeTasks(connection, seasonId, edits);
                connection.commit();
                return true;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save the Battle Pass tasks of season {}", seasonId, e);
            return false;
        }
    }

    private static void writeTasks(Connection connection, int seasonId, List<BattlePassEdits.Task> edits) throws SQLException {
        Set<Integer> existing = new HashSet<>();

        try (PreparedStatement statement = connection.prepareStatement("SELECT `id` FROM `olympus_battlepass_tasks` WHERE `season_id` = ?")) {
            statement.setInt(1, seasonId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) existing.add(set.getInt("id"));
            }
        }

        Set<Integer> kept = new HashSet<>();
        int order = 0;

        for (BattlePassEdits.Task edit : edits) {
            int taskId = existing.contains(edit.id) ? updateTask(connection, edit, order) : insertTask(connection, seasonId, edit, order);

            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `olympus_battlepass_task_levels` WHERE `task_id` = ?")) {
                statement.setInt(1, taskId);
                statement.executeUpdate();
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO `olympus_battlepass_task_levels` (`task_id`, `goal`, `points`) VALUES (?, ?, ?)")) {
                for (BattlePassTask.Level level : edit.levels) {
                    statement.setInt(1, taskId);
                    statement.setInt(2, level.goal);
                    statement.setInt(3, level.points);
                    statement.executeUpdate();
                }
            }

            kept.add(taskId);
            order++;
        }

        for (int taskId : existing) {
            if (kept.contains(taskId)) continue;

            for (String table : new String[]{"olympus_battlepass_task_progress", "olympus_battlepass_task_levels"}) {
                try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + table + "` WHERE `task_id` = ?")) {
                    statement.setInt(1, taskId);
                    statement.executeUpdate();
                }
            }

            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `olympus_battlepass_tasks` WHERE `id` = ?")) {
                statement.setInt(1, taskId);
                statement.executeUpdate();
            }
        }
    }

    private static int updateTask(Connection connection, BattlePassEdits.Task edit, int order) throws SQLException {
        /* A counter of rooms visited means nothing once the task counts chat lines. */
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE p FROM `olympus_battlepass_task_progress` p JOIN `olympus_battlepass_tasks` t ON t.`id` = p.`task_id` WHERE t.`id` = ? AND t.`type` <> ?")) {
            statement.setInt(1, edit.id);
            statement.setString(2, edit.type);
            statement.executeUpdate();
        }

        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE `olympus_battlepass_tasks` SET `type` = ?, `title` = ?, `description` = ?, `sort_order` = ? WHERE `id` = ?")) {
            statement.setString(1, edit.type);
            statement.setString(2, edit.title);
            statement.setString(3, edit.description);
            statement.setInt(4, order);
            statement.setInt(5, edit.id);
            statement.executeUpdate();
        }

        return edit.id;
    }

    private static int insertTask(Connection connection, int seasonId, BattlePassEdits.Task edit, int order) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO `olympus_battlepass_tasks` (`season_id`, `type`, `title`, `description`, `sort_order`) VALUES (?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, seasonId);
            statement.setString(2, edit.type);
            statement.setString(3, edit.title);
            statement.setString(4, edit.description);
            statement.setInt(5, order);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("no generated key for a Battle Pass task");

                return keys.getInt(1);
            }
        }
    }

    private static boolean seasonExists(Connection connection, int seasonId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM `olympus_battlepass_seasons` WHERE `id` = ?")) {
            statement.setInt(1, seasonId);

            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }
}
