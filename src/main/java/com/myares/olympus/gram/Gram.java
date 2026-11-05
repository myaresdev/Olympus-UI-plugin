package com.myares.olympus.gram;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.interactions.InteractionExternalImage;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The "%hotel%gram" phone app: a feed of posts with likes and comments. A post is either a camera
 * photo (published from the camera checkout, picked from the photos the player owns as furni) or
 * a short text. Headers 4850-4865, mirrored in olympus-renderer {@code IncomingHeader}/{@code OutgoingHeader}.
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
    public static final int GET_PHOTOS = 4858;
    public static final int PHOTOS = 4859;
    public static final int PUBLISH_PHOTO = 4860;
    public static final int PUBLISH_TEXT = 4861;
    public static final int NEW_POST = 4862;
    public static final int GET_PROFILE = 4863;
    public static final int PROFILE = 4864;
    public static final int FOLLOW = 4865;

    public static final String POSTS_TABLE = "olympus_gram_posts";
    public static final String LIKES_TABLE = "olympus_gram_likes";
    public static final String COMMENTS_TABLE = "olympus_gram_comments";
    public static final String FOLLOWS_TABLE = "olympus_gram_follows";
    public static final String[] TABLES = {POSTS_TABLE, LIKES_TABLE, COMMENTS_TABLE, FOLLOWS_TABLE};

    public static final int PAGE_SIZE = 20;
    /** The {@code userId} of a feed request that asks for the home feed: the viewer's posts plus those of the friends and the followed users. */
    public static final int FRIENDS_FEED = -1;
    /** The {@code userId} of a feed request that asks for every post, the most liked and commented first. */
    public static final int EXPLORE_FEED = -2;
    public static final int MAX_COMMENT_LENGTH = 160;
    public static final int MAX_TEXT_LENGTH = 280;
    public static final int MAX_URL_LENGTH = 255;
    /** Staff permission that allows removing anyone's comment. */
    public static final String MODERATE_PERMISSION = "acc_supporttool";

    private static final String POST_COLUMNS = "p.id, p.user_id, u.username, u.look, p.room_id, COALESCE(r.name, ''), p.created, p.url, p.message, "
            + "(SELECT COUNT(*) FROM `" + LIKES_TABLE + "` l WHERE l.post_id = p.id), "
            + "(SELECT COUNT(*) FROM `" + COMMENTS_TABLE + "` c WHERE c.post_id = p.id), "
            + "EXISTS(SELECT 1 FROM `" + LIKES_TABLE + "` v WHERE v.post_id = p.id AND v.user_id = ?) ";
    private static final String POST_FROM = "FROM `" + POSTS_TABLE + "` p INNER JOIN users u ON u.id = p.user_id LEFT JOIN rooms r ON r.id = p.room_id ";
    private static final String POPULARITY = "((SELECT COUNT(*) FROM `" + LIKES_TABLE + "` l2 WHERE l2.post_id = p.id) + (SELECT COUNT(*) FROM `" + COMMENTS_TABLE + "` c2 WHERE c2.post_id = p.id))";
    private static final String HOME_FILTER = "WHERE (p.user_id = ? "
            + "OR p.user_id IN (SELECT f.user_two_id FROM messenger_friendships f WHERE f.user_one_id = ?) "
            + "OR p.user_id IN (SELECT w.user_id FROM `" + FOLLOWS_TABLE + "` w WHERE w.follower_id = ?)) ";

    private Gram() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + POSTS_TABLE + "` ("
                        + "`id` INT NOT NULL AUTO_INCREMENT, "
                        + "`user_id` INT NOT NULL, "
                        + "`room_id` INT NOT NULL DEFAULT 0, "
                        + "`url` VARCHAR(" + MAX_URL_LENGTH + ") NOT NULL DEFAULT '', "
                        + "`message` VARCHAR(" + MAX_TEXT_LENGTH + ") NOT NULL DEFAULT '', "
                        + "`created` INT NOT NULL, "
                        + "PRIMARY KEY (`id`), "
                        + "INDEX `author` (`user_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + LIKES_TABLE + "` ("
                        + "`post_id` INT NOT NULL, "
                        + "`user_id` INT NOT NULL, "
                        + "`created` INT NOT NULL, "
                        + "PRIMARY KEY (`post_id`, `user_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + COMMENTS_TABLE + "` ("
                        + "`id` INT NOT NULL AUTO_INCREMENT, "
                        + "`post_id` INT NOT NULL, "
                        + "`user_id` INT NOT NULL, "
                        + "`message` VARCHAR(" + MAX_COMMENT_LENGTH + ") NOT NULL, "
                        + "`created` INT NOT NULL, "
                        + "PRIMARY KEY (`id`), "
                        + "INDEX `post` (`post_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + FOLLOWS_TABLE + "` ("
                        + "`follower_id` INT NOT NULL, "
                        + "`user_id` INT NOT NULL, "
                        + "`created` INT NOT NULL, "
                        + "PRIMARY KEY (`follower_id`, `user_id`), "
                        + "INDEX `followed` (`user_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

                /* the first cut keyed likes and comments on camera_web.photo_id */
                if (SchemaSupport.columnExists(connection, LIKES_TABLE, "photo_id")) {
                    statement.executeUpdate("ALTER TABLE `" + LIKES_TABLE + "` CHANGE `photo_id` `post_id` INT NOT NULL");
                }
                if (SchemaSupport.columnExists(connection, COMMENTS_TABLE, "photo_id")) {
                    statement.executeUpdate("ALTER TABLE `" + COMMENTS_TABLE + "` CHANGE `photo_id` `post_id` INT NOT NULL");
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create the gram tables", e);
        }
    }

    /**
     * One page of the feed. {@code userId > 0} restricts it to that user's posts, {@link #FRIENDS_FEED}
     * is the home feed (the viewer, the messenger friends - stored in both directions, so one side of the
     * table is enough - and the followed users), {@link #EXPLORE_FEED} is every post by popularity;
     * {@code 0} is the whole hotel, newest first.
     */
    public static GramFeedPage feed(int viewerId, int page, int userId) {
        int safePage = Math.max(0, page);
        int scope = userId < 0 ? Math.max(userId, EXPLORE_FEED) : userId;
        List<GramPost> posts = new ArrayList<>();
        boolean hasMore = false;

        String filter = scope > 0 ? "WHERE p.user_id = ? " : scope == FRIENDS_FEED ? HOME_FILTER : "";
        String order = scope == EXPLORE_FEED ? "ORDER BY " + POPULARITY + " DESC, p.id DESC " : "ORDER BY p.id DESC ";
        String sql = "SELECT " + POST_COLUMNS + POST_FROM + filter + order + "LIMIT ? OFFSET ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            statement.setInt(index++, viewerId);
            if (scope > 0) statement.setInt(index++, scope);
            if (scope == FRIENDS_FEED) {
                statement.setInt(index++, viewerId);
                statement.setInt(index++, viewerId);
                statement.setInt(index++, viewerId);
            }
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

        return new GramFeedPage(safePage, scope, hasMore, posts);
    }

    private static GramPost readPost(ResultSet set) throws SQLException {
        return new GramPost(set.getInt(1), set.getInt(2), set.getString(3), set.getString(4), set.getInt(5), set.getString(6),
                set.getInt(7), set.getString(8), set.getString(9), set.getInt(10), set.getInt(11), set.getBoolean(12));
    }

    /** One post as the viewer sees it, or {@code null} when it is gone. */
    public static GramPost post(int viewerId, int postId) {
        String sql = "SELECT " + POST_COLUMNS + POST_FROM + "WHERE p.id = ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, viewerId);
            statement.setInt(2, postId);

            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? readPost(set) : null;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram post query failed", e);
            return null;
        }
    }

    /** The profile header of a user as the viewer sees it, or {@code null} for an unknown user. */
    public static GramProfile profile(int viewerId, int userId) {
        String sql = "SELECT u.id, u.username, u.look, u.motto, "
                + "(SELECT COUNT(*) FROM `" + POSTS_TABLE + "` p WHERE p.user_id = u.id), "
                + "(SELECT COUNT(*) FROM `" + FOLLOWS_TABLE + "` a WHERE a.user_id = u.id), "
                + "(SELECT COUNT(*) FROM `" + FOLLOWS_TABLE + "` b WHERE b.follower_id = u.id), "
                + "EXISTS(SELECT 1 FROM `" + FOLLOWS_TABLE + "` m WHERE m.user_id = u.id AND m.follower_id = ?) "
                + "FROM users u WHERE u.id = ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, viewerId);
            statement.setInt(2, userId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return null;

                return new GramProfile(set.getInt(1), set.getString(2), set.getString(3), set.getString(4) == null ? "" : set.getString(4),
                        set.getInt(5), set.getInt(6), set.getInt(7), set.getBoolean(8));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram profile query failed", e);
            return null;
        }
    }

    /** Follows or unfollows a user; following yourself is ignored. */
    public static void setFollow(int followerId, int userId, boolean follow) {
        if (followerId == userId || userId <= 0) return;

        String sql = follow
                ? "INSERT IGNORE INTO `" + FOLLOWS_TABLE + "` (`follower_id`, `user_id`, `created`) VALUES (?, ?, ?)"
                : "DELETE FROM `" + FOLLOWS_TABLE + "` WHERE `follower_id` = ? AND `user_id` = ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, followerId);
            statement.setInt(2, userId);
            if (follow) statement.setInt(3, Emulator.getIntUnixTimestamp());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram follow update failed", e);
        }
    }

    /** Counters of one post for the viewer, or {@code null} when the post is gone. */
    public static GramPostStats stats(int viewerId, int postId) {
        String sql = "SELECT " + POST_COLUMNS + POST_FROM + "WHERE p.id = ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, viewerId);
            statement.setInt(2, postId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return null;

                return new GramPostStats(set.getInt(1), set.getInt(10), set.getInt(11), set.getBoolean(12));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram stats query failed", e);
            return null;
        }
    }

    public static boolean postExists(int postId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM `" + POSTS_TABLE + "` WHERE `id` = ?")) {
            statement.setInt(1, postId);

            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram post lookup failed", e);
            return false;
        }
    }

    /** The camera photos the player owns as furni (external image items), newest first. */
    public static List<GramPhoto> photos(Habbo owner) {
        List<GramPhoto> photos = new ArrayList<>();

        for (HabboItem item : owner.getInventory().getItemsComponent().getItemsAsValueCollection()) {
            GramPhoto photo = photoOf(item);

            if (photo != null) photos.add(photo);
        }

        photos.sort(Comparator.comparingInt((GramPhoto photo) -> photo.timestamp).reversed());

        return photos;
    }

    /** Reads the camera extra data ({@code {"t":..., "u":..., "s":room, "w":url}}) of an external image furni. */
    static GramPhoto photoOf(HabboItem item) {
        if (!(item instanceof InteractionExternalImage)) return null;

        String extra = item.getExtradata();

        if (extra == null || extra.isEmpty()) return null;

        try {
            JsonElement parsed = JsonParser.parseString(extra);

            if (!parsed.isJsonObject()) return null;

            JsonObject data = parsed.getAsJsonObject();
            String url = data.has("w") && data.get("w").isJsonPrimitive() ? data.get("w").getAsString() : "";
            int timestamp = data.has("t") && data.get("t").isJsonPrimitive() ? data.get("t").getAsInt() : 0;
            int roomId = data.has("s") && data.get("s").isJsonPrimitive() ? data.get("s").getAsInt() : 0;

            if (url.isEmpty() || url.length() > MAX_URL_LENGTH) return null;

            return new GramPhoto(item.getId(), url, timestamp, roomId);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Posts a photo the player owns; false when the furni is not theirs, not a photo, or already posted. */
    public static boolean publishPhoto(Habbo author, int itemId) {
        HabboItem item = author.getInventory().getItemsComponent().getHabboItem(itemId);
        GramPhoto photo = item == null ? null : photoOf(item);

        if (photo == null) return false;

        return insertPost(author.getHabboInfo().getId(), photo.roomId, photo.url, "", true);
    }

    /** Mirrors a photo published from the camera checkout ({@code UserPublishPictureEvent}) into the feed. */
    public static void publishCameraPhoto(Habbo author, String url, int roomId) {
        if (url == null || url.isEmpty() || url.length() > MAX_URL_LENGTH) return;

        insertPost(author.getHabboInfo().getId(), roomId, url, "", true);
    }

    /** Posts a short text after the hotel word filter; false when nothing was stored (empty text, muted author). */
    public static boolean publishText(Habbo author, String message) {
        if (message == null) return false;

        String text = message.trim();

        if (text.isEmpty()) return false;
        if (text.length() > MAX_TEXT_LENGTH) text = text.substring(0, MAX_TEXT_LENGTH);
        if (!author.getHabboStats().allowTalk()) return false;

        text = Emulator.getGameEnvironment().getWordFilter().filter(text, author);

        int roomId = author.getHabboInfo().getCurrentRoom() == null ? 0 : author.getHabboInfo().getCurrentRoom().getId();

        return insertPost(author.getHabboInfo().getId(), roomId, "", text, false);
    }

    private static boolean insertPost(int userId, int roomId, String url, String message, boolean uniqueUrl) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (uniqueUrl) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT 1 FROM `" + POSTS_TABLE + "` WHERE `user_id` = ? AND `url` = ?")) {
                    statement.setInt(1, userId);
                    statement.setString(2, url);

                    try (ResultSet set = statement.executeQuery()) {
                        if (set.next()) return false;
                    }
                }
            }

            int postId;

            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO `" + POSTS_TABLE + "` (`user_id`, `room_id`, `url`, `message`, `created`) VALUES (?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, userId);
                statement.setInt(2, roomId);
                statement.setString(3, url);
                statement.setString(4, message);
                statement.setInt(5, Emulator.getIntUnixTimestamp());
                statement.executeUpdate();

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    postId = keys.next() ? keys.getInt(1) : 0;
                }
            }

            if (postId > 0) announce(postId, userId);

            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram post insert failed", e);
            return false;
        }
    }

    /**
     * Pushes a fresh post to every online player so the open feeds grow in place. {@code inHome} tells
     * each receiver whether the author belongs to their home feed (themselves, a friend, someone they follow).
     */
    private static void announce(int postId, int authorId) {
        GramPost post = post(authorId, postId);

        if (post == null) return;

        Set<Integer> followers = followersOf(authorId);

        for (Habbo habbo : Emulator.getGameEnvironment().getHabboManager().getOnlineHabbos().values()) {
            if (habbo.getClient() == null) continue;

            int receiverId = habbo.getHabboInfo().getId();
            boolean inHome = receiverId == authorId
                    || followers.contains(receiverId)
                    || (habbo.getMessenger() != null && habbo.getMessenger().getFriends().containsKey(authorId));

            habbo.getClient().sendResponse(new GramNewPostComposer(post, inHome));
        }
    }

    private static Set<Integer> followersOf(int userId) {
        Set<Integer> followers = new HashSet<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT `follower_id` FROM `" + FOLLOWS_TABLE + "` WHERE `user_id` = ?")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) followers.add(set.getInt(1));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram followers query failed", e);
        }

        return followers;
    }

    public static void setLike(int userId, int postId, boolean liked) {
        String sql = liked
                ? "INSERT IGNORE INTO `" + LIKES_TABLE + "` (`post_id`, `user_id`, `created`) VALUES (?, ?, ?)"
                : "DELETE FROM `" + LIKES_TABLE + "` WHERE `post_id` = ? AND `user_id` = ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, postId);
            statement.setInt(2, userId);
            if (liked) statement.setInt(3, Emulator.getIntUnixTimestamp());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram like update failed", e);
        }
    }

    public static List<GramComment> comments(Habbo viewer, int postId) {
        List<GramComment> comments = new ArrayList<>();
        int viewerId = viewer.getHabboInfo().getId();
        boolean moderator = viewer.hasPermission(MODERATE_PERMISSION);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT c.id, c.user_id, u.username, u.look, c.message, c.created "
                             + "FROM `" + COMMENTS_TABLE + "` c INNER JOIN users u ON u.id = c.user_id "
                             + "WHERE c.post_id = ? ORDER BY c.id ASC")) {
            statement.setInt(1, postId);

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

    /** Stores a comment after the hotel word filter; returns false when nothing was stored (empty text, muted author, missing post). */
    public static boolean addComment(Habbo author, int postId, String message) {
        if (message == null) return false;

        String text = message.trim();

        if (text.isEmpty()) return false;
        if (text.length() > MAX_COMMENT_LENGTH) text = text.substring(0, MAX_COMMENT_LENGTH);
        if (!author.getHabboStats().allowTalk()) return false;
        if (!postExists(postId)) return false;

        text = Emulator.getGameEnvironment().getWordFilter().filter(text, author);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `" + COMMENTS_TABLE + "` (`post_id`, `user_id`, `message`, `created`) VALUES (?, ?, ?, ?)")) {
            statement.setInt(1, postId);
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

    /** Removes a comment the actor wrote, or any comment when the actor holds {@link #MODERATE_PERMISSION}; returns the post id or 0. */
    public static int deleteComment(Habbo actor, int commentId) {
        boolean moderator = actor.hasPermission(MODERATE_PERMISSION);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            int postId;

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT `post_id`, `user_id` FROM `" + COMMENTS_TABLE + "` WHERE `id` = ?")) {
                statement.setInt(1, commentId);

                try (ResultSet set = statement.executeQuery()) {
                    if (!set.next()) return 0;
                    if (!moderator && set.getInt(2) != actor.getHabboInfo().getId()) return 0;

                    postId = set.getInt(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + COMMENTS_TABLE + "` WHERE `id` = ?")) {
                statement.setInt(1, commentId);
                statement.executeUpdate();
            }

            return postId;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> gram comment delete failed", e);
            return 0;
        }
    }
}
