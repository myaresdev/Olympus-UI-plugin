package com.myares.olympus.messenger;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persistent private chat behind the phone messenger. Arcturus itself drops a private message to an
 * offline friend and keeps nothing: here every message lands in {@code messenger_messages} (the
 * Polaris history schema, so a database that already has the tables keeps working), the recipient
 * gets it live when online and as unread history at the next login otherwise. Nothing is ever
 * deleted: the sender can hide his own message for everyone within {@link #DELETE_WINDOW_SECONDS}
 * ({@code deleted_at}), and a user can clear a conversation for himself only
 * ({@code messenger_members.cleared_before_id}); the peer and the database keep the full thread.
 * <p>
 * Headers mirror olympus-renderer: client to server 4900-4905, server to client 4900-4906.
 */
public final class OlympusMessenger {
    private static final Logger LOGGER = LoggerFactory.getLogger(OlympusMessenger.class);

    public static final int REQUEST_CONVERSATIONS = 4900;
    public static final int REQUEST_HISTORY = 4901;
    public static final int SEND_MESSAGE = 4902;
    public static final int MARK_READ = 4903;
    public static final int DELETE_MESSAGE = 4904;
    public static final int CLEAR_CONVERSATION = 4905;

    public static final int CONVERSATIONS = 4900;
    public static final int HISTORY = 4901;
    public static final int MESSAGE_ACK = 4902;
    public static final int MESSAGE_FAILED = 4903;
    public static final int MESSAGE = 4904;
    public static final int READ_CURSOR = 4905;
    public static final int MESSAGE_DELETED = 4906;

    public static final int TYPE_DIRECT = 0;
    public static final int ERROR_NOT_FRIEND = 1;
    public static final int ERROR_MUTED = 2;
    public static final int ERROR_INVALID = 3;

    public static final String CONVERSATIONS_TABLE = "messenger_conversations";
    public static final String MEMBERS_TABLE = "messenger_members";
    public static final String MESSAGES_TABLE = "messenger_messages";
    public static final String[] TABLES = {CONVERSATIONS_TABLE, MEMBERS_TABLE, MESSAGES_TABLE};
    public static final String DELETED_AT = "deleted_at";
    public static final String DELETED_BY = "deleted_by";
    public static final String CLEARED_BEFORE_ID = "cleared_before_id";

    public static final int MAX_MESSAGE_LENGTH = 255;
    public static final int MAX_METADATA_LENGTH = 1024;
    public static final int PAGE_SIZE = 50;
    public static final int DELETE_WINDOW_SECONDS = 120;

    private static final String VISIBLE = "m.deleted_at IS NULL AND m.id > COALESCE(mb.cleared_before_id, 0) ";

    private OlympusMessenger() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + CONVERSATIONS_TABLE + "` ("
                        + "`id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT, "
                        + "`type` ENUM('direct','group') NOT NULL, "
                        + "`direct_key` VARCHAR(64) NULL, "
                        + "`name` VARCHAR(100) NULL, "
                        + "`created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "`updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, "
                        + "PRIMARY KEY (`id`), "
                        + "UNIQUE KEY `uq_messenger_direct_key` (`direct_key`), "
                        + "KEY `idx_messenger_updated` (`updated_at`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + MEMBERS_TABLE + "` ("
                        + "`conversation_id` BIGINT UNSIGNED NOT NULL, "
                        + "`user_id` INT NOT NULL, "
                        + "`role` ENUM('member','admin') NOT NULL DEFAULT 'member', "
                        + "`joined_message_id` BIGINT UNSIGNED NULL, "
                        + "`left_message_id` BIGINT UNSIGNED NULL, "
                        + "`last_read_message_id` BIGINT UNSIGNED NULL, "
                        + "`joined_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "`left_at` TIMESTAMP NULL DEFAULT NULL, "
                        + "PRIMARY KEY (`conversation_id`, `user_id`), "
                        + "KEY `idx_messenger_member_user` (`user_id`, `left_at`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + MESSAGES_TABLE + "` ("
                        + "`id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT, "
                        + "`conversation_id` BIGINT UNSIGNED NOT NULL, "
                        + "`sender_id` INT NOT NULL, "
                        + "`type` TINYINT UNSIGNED NOT NULL DEFAULT 0, "
                        + "`message` VARCHAR(" + MAX_MESSAGE_LENGTH + ") NOT NULL, "
                        + "`metadata` VARCHAR(" + MAX_METADATA_LENGTH + ") NULL, "
                        + "`created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "PRIMARY KEY (`id`), "
                        + "KEY `idx_messenger_page` (`conversation_id`, `id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

                if (!SchemaSupport.columnExists(connection, MESSAGES_TABLE, DELETED_AT)) {
                    statement.executeUpdate("ALTER TABLE `" + MESSAGES_TABLE + "` ADD COLUMN `" + DELETED_AT + "` INT NULL, ADD COLUMN `" + DELETED_BY + "` INT NULL");
                }
                if (!SchemaSupport.columnExists(connection, MEMBERS_TABLE, CLEARED_BEFORE_ID)) {
                    statement.executeUpdate("ALTER TABLE `" + MEMBERS_TABLE + "` ADD COLUMN `" + CLEARED_BEFORE_ID + "` BIGINT UNSIGNED NULL");
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create the messenger tables", e);
        }
    }

    public static String directKey(int userA, int userB) {
        return Math.min(userA, userB) + ":" + Math.max(userA, userB);
    }

    public static int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }

    public static Habbo online(int userId) {
        return Emulator.getGameEnvironment().getHabboManager().getHabbo(userId);
    }

    /** The direct conversation between two users, created with both members when missing. */
    public static long directConversation(int userA, int userB) {
        String key = directKey(userA, userB);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            long id = 0;

            try (PreparedStatement statement = connection.prepareStatement("SELECT `id` FROM `" + CONVERSATIONS_TABLE + "` WHERE `direct_key` = ?")) {
                statement.setString(1, key);

                try (ResultSet set = statement.executeQuery()) {
                    if (set.next()) id = set.getLong(1);
                }
            }

            if (id == 0) {
                try (PreparedStatement statement = connection.prepareStatement("INSERT INTO `" + CONVERSATIONS_TABLE + "` (`type`, `direct_key`) VALUES ('direct', ?)", Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, key);
                    statement.executeUpdate();

                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (keys.next()) id = keys.getLong(1);
                    }
                }
            }

            try (PreparedStatement statement = connection.prepareStatement("INSERT IGNORE INTO `" + MEMBERS_TABLE + "` (`conversation_id`, `user_id`) VALUES (?, ?), (?, ?)")) {
                statement.setLong(1, id);
                statement.setInt(2, userA);
                statement.setLong(3, id);
                statement.setInt(4, userB);
                statement.executeUpdate();
            }

            return id;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not open the conversation {}", key, e);
            return 0;
        }
    }

    /** The other member of a direct conversation, or {@code 0} when the viewer is not part of it. */
    public static int peerOf(long conversationId, int viewerId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT c.`direct_key` FROM `" + CONVERSATIONS_TABLE + "` c "
                     + "INNER JOIN `" + MEMBERS_TABLE + "` mb ON mb.conversation_id = c.id AND mb.user_id = ? WHERE c.id = ? AND c.type = 'direct'")) {
            statement.setInt(1, viewerId);
            statement.setLong(2, conversationId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return 0;

                String[] ids = set.getString(1).split(":", 2);
                int first = Integer.parseInt(ids[0]);
                int second = Integer.parseInt(ids[1]);

                return first == viewerId ? second : first;
            }
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Olympus UI -> could not read conversation {}", conversationId, e);
            return 0;
        }
    }

    public static StoredMessage store(long conversationId, int senderId, int type, String message, String metadata) {
        int createdAt = now();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            long id;

            try (PreparedStatement statement = connection.prepareStatement("INSERT INTO `" + MESSAGES_TABLE + "` (`conversation_id`, `sender_id`, `type`, `message`, `metadata`, `created_at`) VALUES (?, ?, ?, ?, ?, FROM_UNIXTIME(?))", Statement.RETURN_GENERATED_KEYS)) {
                statement.setLong(1, conversationId);
                statement.setInt(2, senderId);
                statement.setInt(3, type);
                statement.setString(4, message);
                statement.setString(5, metadata);
                statement.setInt(6, createdAt);
                statement.executeUpdate();

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) return null;

                    id = keys.getLong(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement("UPDATE `" + CONVERSATIONS_TABLE + "` SET `updated_at` = FROM_UNIXTIME(?) WHERE `id` = ?")) {
                statement.setInt(1, createdAt);
                statement.setLong(2, conversationId);
                statement.executeUpdate();
            }

            return new StoredMessage(id, conversationId, senderId, type, message, metadata, createdAt);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not store a message in conversation {}", conversationId, e);
            return null;
        }
    }

    /** Every direct conversation of the viewer that still has a visible message, newest first. */
    public static List<ConversationSummary> conversations(int viewerId) {
        List<ConversationSummary> list = new ArrayList<>();
        String sql = "SELECT c.id, c.direct_key, UNIX_TIMESTAMP(c.updated_at), "
                + "(SELECT MAX(m.id) FROM `" + MESSAGES_TABLE + "` m WHERE m.conversation_id = c.id AND " + VISIBLE + "), "
                + "(SELECT COUNT(*) FROM `" + MESSAGES_TABLE + "` m WHERE m.conversation_id = c.id AND m.sender_id <> ? AND m.id > COALESCE(mb.last_read_message_id, 0) AND " + VISIBLE + ") "
                + "FROM `" + CONVERSATIONS_TABLE + "` c INNER JOIN `" + MEMBERS_TABLE + "` mb ON mb.conversation_id = c.id AND mb.user_id = ? "
                + "WHERE c.type = 'direct' ORDER BY c.updated_at DESC LIMIT 200";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, viewerId);
            statement.setInt(2, viewerId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    long lastMessageId = set.getLong(4);

                    if (set.wasNull() || lastMessageId == 0) continue;

                    String[] ids = set.getString(2).split(":", 2);
                    int first = Integer.parseInt(ids[0]);
                    int second = Integer.parseInt(ids[1]);
                    int peerId = first == viewerId ? second : first;

                    list.add(new ConversationSummary(set.getLong(1), peerId, username(connection, peerId), lastMessageId, set.getInt(5), set.getInt(3)));
                }
            }
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Olympus UI -> could not list the conversations of {}", viewerId, e);
        }

        return list;
    }

    private static String username(Connection connection, int userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT `username` FROM `users` WHERE `id` = ?")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getString(1) : "";
            }
        }
    }

    /**
     * One page of a conversation as the viewer may see it, oldest first: {@code beforeMessageId > 0}
     * returns the messages older than that one. The second element of the result tells whether older
     * messages remain.
     */
    public static HistoryPage history(long conversationId, int viewerId, long beforeMessageId, int limit) {
        int size = Math.max(1, Math.min(limit, PAGE_SIZE));
        List<StoredMessage> messages = new ArrayList<>();
        boolean hasMore = false;
        String sql = "SELECT m.id, m.sender_id, m.type, m.message, COALESCE(m.metadata, ''), UNIX_TIMESTAMP(m.created_at) "
                + "FROM `" + MESSAGES_TABLE + "` m INNER JOIN `" + MEMBERS_TABLE + "` mb ON mb.conversation_id = m.conversation_id AND mb.user_id = ? "
                + "WHERE m.conversation_id = ? AND " + VISIBLE + (beforeMessageId > 0 ? "AND m.id < ? " : "")
                + "ORDER BY m.id DESC LIMIT ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            statement.setInt(index++, viewerId);
            statement.setLong(index++, conversationId);
            if (beforeMessageId > 0) statement.setLong(index++, beforeMessageId);
            statement.setInt(index, size + 1);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    if (messages.size() == size) {
                        hasMore = true;
                        break;
                    }

                    messages.add(new StoredMessage(set.getLong(1), conversationId, set.getInt(2), set.getInt(3), set.getString(4), set.getString(5), set.getInt(6)));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read conversation {}", conversationId, e);
        }

        Collections.reverse(messages);

        return new HistoryPage(messages, hasMore);
    }

    public static boolean markRead(long conversationId, int viewerId, long messageId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE `" + MEMBERS_TABLE + "` SET `last_read_message_id` = GREATEST(COALESCE(`last_read_message_id`, 0), ?) WHERE `conversation_id` = ? AND `user_id` = ?")) {
            statement.setLong(1, messageId);
            statement.setLong(2, conversationId);
            statement.setInt(3, viewerId);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not mark conversation {} read", conversationId, e);
            return false;
        }
    }

    /**
     * Hides a message for everyone when the caller sent it less than {@link #DELETE_WINDOW_SECONDS}
     * ago; the row stays with {@code deleted_at}/{@code deleted_by}. Returns the conversation id, or
     * {@code 0} when nothing changed.
     */
    public static long deleteMessage(long messageId, int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            long conversationId;

            try (PreparedStatement statement = connection.prepareStatement("SELECT `conversation_id` FROM `" + MESSAGES_TABLE + "` WHERE `id` = ? AND `sender_id` = ? AND `deleted_at` IS NULL AND `created_at` >= FROM_UNIXTIME(?)")) {
                statement.setLong(1, messageId);
                statement.setInt(2, userId);
                statement.setInt(3, now() - DELETE_WINDOW_SECONDS);

                try (ResultSet set = statement.executeQuery()) {
                    if (!set.next()) return 0;

                    conversationId = set.getLong(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement("UPDATE `" + MESSAGES_TABLE + "` SET `deleted_at` = ?, `deleted_by` = ? WHERE `id` = ? AND `deleted_at` IS NULL")) {
                statement.setInt(1, now());
                statement.setInt(2, userId);
                statement.setLong(3, messageId);

                return statement.executeUpdate() > 0 ? conversationId : 0;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not delete message {}", messageId, e);
            return 0;
        }
    }

    /** Clears the conversation for the caller only: everything up to the newest message disappears from his history. */
    public static boolean clearConversation(long conversationId, int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE `" + MEMBERS_TABLE + "` SET `" + CLEARED_BEFORE_ID + "` = (SELECT COALESCE(MAX(`id`), 0) FROM `" + MESSAGES_TABLE + "` WHERE `conversation_id` = ?), "
                     + "`last_read_message_id` = GREATEST(COALESCE(`last_read_message_id`, 0), (SELECT COALESCE(MAX(`id`), 0) FROM `" + MESSAGES_TABLE + "` WHERE `conversation_id` = ?)) "
                     + "WHERE `conversation_id` = ? AND `user_id` = ?")) {
            statement.setLong(1, conversationId);
            statement.setLong(2, conversationId);
            statement.setLong(3, conversationId);
            statement.setInt(4, userId);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not clear conversation {} for {}", conversationId, userId, e);
            return false;
        }
    }

    public static final class HistoryPage {
        public final List<StoredMessage> messages;
        public final boolean hasMore;

        HistoryPage(List<StoredMessage> messages, boolean hasMore) {
            this.messages = messages;
            this.hasMore = hasMore;
        }
    }
}
