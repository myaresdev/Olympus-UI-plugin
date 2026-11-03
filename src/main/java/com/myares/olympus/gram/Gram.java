package com.myares.olympus.gram;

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
 * The "%hotel%gram" phone app: the photos players publish from the camera (Arcturus' own
 * {@code camera_web}) shown as a feed with likes and comments. Headers 4850-4857, mirrored in
 * olympus-renderer {@code IncomingHeader}/{@code OutgoingHeader}.
 */
public final class Gram {
    private static final Logger LOGGER = LoggerFactory.getLogger(Gram.class);

    public static final int GET_FEED = 4850;
    public static final int FEED = 4851;
    public static final int LIKE = 4852;
    public static final int POST_UPDATE = 4853;
    public static final int GET_COMMENTS = 4854;
    public static final int COMMENTS = 4855;
    public static final int COMMENT = 4856;
    public static final int DELETE_COMMENT = 4857;

    public static final String LIKES_TABLE = "olympus_gram_likes";
    public static final String COMMENTS_TABLE = "olympus_gram_comments";
    public static final String[] TABLES = {LIKES_TABLE, COMMENTS_TABLE};

    public static final int PAGE_SIZE = 20;
    public static final int MAX_COMMENT_LENGTH = 160;
    /** Staff permission that allows removing anyone's comment. */
    public static final String MODERATE_PERMISSION = "acc_supporttool";

    private static final String POST_COLUMNS = "p.id, p.user_id, u.username, u.look, p.room_id, COALESCE(r.name, ''), p.timestamp, p.url, "
            + "(SELECT COUNT(*) FROM `" + LIKES_TABLE + "` l WHERE l.photo_id = p.id), "
            + "(SELECT COUNT(*) FROM `" + COMMENTS_TABLE + "` c WHERE c.photo_id = p.id), "
            + "EXISTS(SELECT 1 FROM `" + LIKES_TABLE + "` v WHERE v.photo_id = p.id AND v.user_id = ?) ";
    private static final String POST_FROM = "FROM camera_web p INNER JOIN users u ON u.id = p.user_id LEFT JOIN rooms r ON r.id = p.room_id ";

    /** camera_web.visible is a CMS moderation column, not part of the Arcturus schema: filter on it only when present. */
    private static volatile boolean hasVisibleColumn = false;

    private Gram() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + LIKES_TABLE + "` ("
                        + "`photo_id` INT NOT NULL, "
                        + "`user_id` INT NOT NULL, "
                        + "`created` INT NOT NULL, "
                        + "PRIMARY KEY (`photo_id`, `user_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + COMMENTS_TABLE + "` ("
                        + "`id` INT NOT NULL AUTO_INCREMENT, "
                        + "`photo_id` INT NOT NULL, "
                        + "`user_id` INT NOT NULL, "
                        + "`message` VARCHAR(" + MAX_COMMENT_LENGTH + ") NOT NULL, "
                        + "`created` INT NOT NULL, "
                        + "PRIMARY KEY (`id`), "
                        + "INDEX `photo` (`photo_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }

            hasVisibleColumn = SchemaSupport.columnExists(connection, "camera_web", "visible");
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create the gram tables", e);
        }
    }

    private static String visibleClause() {
        return hasVisibleColumn ? "AND p.visible = 1 " : "";
    }

    /** One page of the feed, newest first; {@code userId > 0} restricts it to that user's photos. */
    public static GramFeedPage feed(int viewerId, int page, int userId) {
        int safePage = Math.max(0, page);
        List<GramPost> posts = new ArrayList<>();
        boolean hasMore = false;

        String sql = "SELECT " + POST_COLUMNS + POST_FROM + "WHERE 1 = 1 " + visibleClause()
                + (userId > 0 ? "AND p.user_id = ? " : "")
                + "ORDER BY p.id DESC LIMIT ? OFFSET ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            statement.setInt(index++, viewerId);
            if (userId > 0) statement.setInt(index++, userId);
            statement.setInt(index++, PAGE_SIZE + 1);
            statement.setInt(index, safePage * PAGE_SIZE);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    if (posts.size() == PAGE_SIZE) {
                        hasMore = true;
                        break;
                    }
                    posts.add(readPost(set));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram feed query failed", e);
        }

        return new GramFeedPage(safePage, Math.max(0, userId), hasMore, posts);
    }

    private static GramPost readPost(ResultSet set) throws SQLException {
        return new GramPost(set.getInt(1), set.getInt(2), set.getString(3), set.getString(4), set.getInt(5), set.getString(6),
                set.getInt(7), set.getString(8), set.getInt(9), set.getInt(10), set.getBoolean(11));
    }

    /** Counters of one photo for the viewer, or {@code null} when the photo is gone or hidden. */
    public static GramPostStats stats(int viewerId, int photoId) {
        String sql = "SELECT " + POST_COLUMNS + POST_FROM + "WHERE p.id = ? " + visibleClause();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, viewerId);
            statement.setInt(2, photoId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return null;

                return new GramPostStats(set.getInt(1), set.getInt(9), set.getInt(10), set.getBoolean(11));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram stats query failed", e);
            return null;
        }
    }

    public static boolean photoExists(int photoId) {
        String sql = "SELECT 1 FROM camera_web p WHERE p.id = ? " + visibleClause();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, photoId);

            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram photo lookup failed", e);
            return false;
        }
    }

    public static void setLike(int userId, int photoId, boolean liked) {
        String sql = liked
                ? "INSERT IGNORE INTO `" + LIKES_TABLE + "` (`photo_id`, `user_id`, `created`) VALUES (?, ?, ?)"
                : "DELETE FROM `" + LIKES_TABLE + "` WHERE `photo_id` = ? AND `user_id` = ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, photoId);
            statement.setInt(2, userId);
            if (liked) statement.setInt(3, Emulator.getIntUnixTimestamp());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram like update failed", e);
        }
    }

    public static List<GramComment> comments(Habbo viewer, int photoId) {
        List<GramComment> comments = new ArrayList<>();
        int viewerId = viewer.getHabboInfo().getId();
        boolean moderator = viewer.hasPermission(MODERATE_PERMISSION);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT c.id, c.user_id, u.username, u.look, c.message, c.created "
                             + "FROM `" + COMMENTS_TABLE + "` c INNER JOIN users u ON u.id = c.user_id "
                             + "WHERE c.photo_id = ? ORDER BY c.id ASC")) {
            statement.setInt(1, photoId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    int userId = set.getInt(2);
                    comments.add(new GramComment(set.getInt(1), userId, set.getString(3), set.getString(4), set.getString(5), set.getInt(6),
                            moderator || userId == viewerId));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram comments query failed", e);
            return Collections.emptyList();
        }

        return comments;
    }

    /** Stores a comment after the hotel word filter; returns false when nothing was stored (empty text, muted author, missing photo). */
    public static boolean addComment(Habbo author, int photoId, String message) {
        if (message == null) return false;

        String text = message.trim();

        if (text.isEmpty()) return false;
        if (text.length() > MAX_COMMENT_LENGTH) text = text.substring(0, MAX_COMMENT_LENGTH);
        if (!author.getHabboStats().allowTalk()) return false;
        if (!photoExists(photoId)) return false;

        text = Emulator.getGameEnvironment().getWordFilter().filter(text, author);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `" + COMMENTS_TABLE + "` (`photo_id`, `user_id`, `message`, `created`) VALUES (?, ?, ?, ?)")) {
            statement.setInt(1, photoId);
            statement.setInt(2, author.getHabboInfo().getId());
            statement.setString(3, text);
            statement.setInt(4, Emulator.getIntUnixTimestamp());
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram comment insert failed", e);
            return false;
        }
    }

    /** Removes a comment the actor wrote, or any comment when the actor holds {@link #MODERATE_PERMISSION}; returns the photo id or 0. */
    public static int deleteComment(Habbo actor, int commentId) {
        boolean moderator = actor.hasPermission(MODERATE_PERMISSION);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            int photoId;

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT `photo_id`, `user_id` FROM `" + COMMENTS_TABLE + "` WHERE `id` = ?")) {
                statement.setInt(1, commentId);

                try (ResultSet set = statement.executeQuery()) {
                    if (!set.next()) return 0;
                    if (!moderator && set.getInt(2) != actor.getHabboInfo().getId()) return 0;

                    photoId = set.getInt(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + COMMENTS_TABLE + "` WHERE `id` = ?")) {
                statement.setInt(1, commentId);
                statement.executeUpdate();
            }

            return photoId;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram comment delete failed", e);
            return 0;
        }
    }
}
