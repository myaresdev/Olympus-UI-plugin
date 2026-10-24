package com.myares.olympus.profile;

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
import java.util.concurrent.ConcurrentHashMap;

/**
 * The block list (packets 485 / 697 / 1886 / 2649 / 366): user ids, separate from the ignore list
 * (which Arcturus keys by id in users_ignored but the client by name). The server owns the list and
 * the client decides what to hide.
 */
public final class UserBlocks {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserBlocks.class);

    public static final int GET_BLOCKED_USERS = 485;
    public static final int BLOCK_USER = 697;
    public static final int UNBLOCK_USER = 1886;
    public static final int BLOCK_LIST = 2649;
    public static final int BLOCK_RESULT = 366;

    public static final String TABLE = "olympus_user_blocks";

    private static final ConcurrentHashMap<Integer, List<Integer>> CACHE = new ConcurrentHashMap<>();

    private UserBlocks() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                        + "`user_id` INT(11) NOT NULL, "
                        + "`target_id` INT(11) NOT NULL, "
                        + "PRIMARY KEY (`user_id`, `target_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }
            LOGGER.info("Olympus UI -> table {} created.", TABLE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create " + TABLE, e);
        }
    }

    public static List<Integer> of(int userId) {
        return new ArrayList<>(CACHE.computeIfAbsent(userId, UserBlocks::load));
    }

    public static boolean isBlocked(int userId, int targetId) {
        return CACHE.computeIfAbsent(userId, UserBlocks::load).contains(targetId);
    }

    public static void forget(int userId) {
        CACHE.remove(userId);
    }

    /* Returns false when nothing changed (self, invalid id or already blocked) so no result packet goes out. */
    public static boolean block(int userId, int targetId) {
        if (targetId <= 0 || targetId == userId || isBlocked(userId, targetId)) return false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT IGNORE INTO `" + TABLE + "` (user_id, target_id) VALUES (?, ?)")) {
            statement.setInt(1, userId);
            statement.setInt(2, targetId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not block user " + targetId + " for user " + userId, e);
            return false;
        }

        CACHE.computeIfAbsent(userId, UserBlocks::load).add(targetId);
        return true;
    }

    public static boolean unblock(int userId, int targetId) {
        if (!isBlocked(userId, targetId)) return false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + TABLE + "` WHERE user_id = ? AND target_id = ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, targetId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not unblock user " + targetId + " for user " + userId, e);
            return false;
        }

        CACHE.computeIfAbsent(userId, UserBlocks::load).remove(Integer.valueOf(targetId));
        return true;
    }

    private static List<Integer> load(int userId) {
        List<Integer> blocked = new ArrayList<>();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT target_id FROM `" + TABLE + "` WHERE user_id = ?")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) blocked.add(set.getInt("target_id"));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read block list of user {}", userId, e);
        }
        return java.util.Collections.synchronizedList(blocked);
    }
}
