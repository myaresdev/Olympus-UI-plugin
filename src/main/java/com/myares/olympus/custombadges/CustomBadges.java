package com.myares.olympus.custombadges;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboBadge;
import com.eu.habbo.habbohotel.users.inventory.BadgesComponent;
import com.eu.habbo.messages.outgoing.inventory.InventoryBadgesComposer;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * User-drawn badges, five per account. The code {@code CUSTxxxxx-timestamp}
 * changes on every edit so cached images never go stale; the file lives in the
 * stock badge folder ({@code olympus.badges.custom.dir}) and the row in
 * {@code user_custom_badge}, the table Polaris uses for the same feature.
 */
public final class CustomBadges {
    private static final Logger LOGGER = LoggerFactory.getLogger(CustomBadges.class);

    public static final int REQUEST_LIST = 9450;
    public static final int SAVE = 9451;
    public static final int DELETE = 9452;
    public static final int REQUEST_TEXTS = 9453;

    public static final int LIST = 9450;
    public static final int RESULT = 9451;
    public static final int TEXTS = 9452;

    public static final int ACTION_SAVE = 0;
    public static final int ACTION_DELETE = 1;

    public static final String TABLE = "user_custom_badge";
    public static final String CONFIG_DIR = "olympus.badges.custom.dir";
    public static final String CONFIG_PRICE = "olympus.badges.custom.price";
    public static final String CONFIG_CURRENCY = "olympus.badges.custom.currency";
    public static final String CONFIG_MAX = "olympus.badges.custom.max";

    public static final int CURRENCY_CREDITS = -1;
    public static final int DEFAULT_MAX = 5;

    private static final int ID_SUFFIX_LENGTH = 5;
    private static final char[] ID_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final Pattern ID_PATTERN = Pattern.compile("^CUST[A-Z0-9]{" + ID_SUFFIX_LENGTH + "}-\\d+$");

    private static final int RATE_LIMIT_OPS = 5;
    private static final long RATE_LIMIT_WINDOW_MS = 60_000L;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<Integer, long[]> RATE_BUCKETS = new ConcurrentHashMap<Integer, long[]>();
    private static final Map<Integer, Object> USER_LOCKS = new ConcurrentHashMap<Integer, Object>();

    private CustomBadges() {
    }

    public static final class CustomBadge {
        public final int id;
        public final int userId;
        public final String badgeId;
        public final String name;
        public final String description;
        public final int dateCreated;
        public final int dateEdit;

        CustomBadge(int id, int userId, String badgeId, String name, String description, int dateCreated, int dateEdit) {
            this.id = id;
            this.userId = userId;
            this.badgeId = badgeId;
            this.name = name;
            this.description = description;
            this.dateCreated = dateCreated;
            this.dateEdit = dateEdit;
        }

        CustomBadge(ResultSet set) throws SQLException {
            this(set.getInt("id"), set.getInt("user_id"), set.getString("badge_id"), set.getString("badge_name"),
                    set.getString("badge_description"), set.getInt("date_created"), set.getInt("date_edit"));
        }
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (!SchemaSupport.tableExists(connection, TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                            + "`id` INT NOT NULL AUTO_INCREMENT, "
                            + "`user_id` INT NOT NULL, "
                            + "`badge_id` VARCHAR(64) NOT NULL, "
                            + "`badge_name` VARCHAR(64) NOT NULL DEFAULT '', "
                            + "`badge_description` VARCHAR(255) NOT NULL DEFAULT '', "
                            + "`date_created` INT NOT NULL DEFAULT 0, "
                            + "`date_edit` INT NOT NULL DEFAULT 0, "
                            + "PRIMARY KEY (`id`), UNIQUE KEY `badge_id` (`badge_id`), KEY `user_id` (`user_id`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                }
                LOGGER.info("Olympus UI -> table {} created.", TABLE);
            }

            boolean added = false;
            added |= seedSetting(connection, CONFIG_DIR, "");
            added |= seedSetting(connection, CONFIG_PRICE, "0");
            added |= seedSetting(connection, CONFIG_CURRENCY, String.valueOf(CURRENCY_CREDITS));
            added |= seedSetting(connection, CONFIG_MAX, String.valueOf(DEFAULT_MAX));

            if (added) {
                Emulator.getConfig().reload();
                LOGGER.info("Olympus UI -> custom badge settings added to emulator_settings.");
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the custom badge table", e);
        }
    }

    private static boolean seedSetting(Connection connection, String key, String value) throws SQLException {
        try (PreparedStatement exists = connection.prepareStatement("SELECT 1 FROM `emulator_settings` WHERE `key` = ?")) {
            exists.setString(1, key);

            try (ResultSet set = exists.executeQuery()) {
                if (set.next()) return false;
            }
        }

        try (PreparedStatement insert = connection.prepareStatement("INSERT INTO `emulator_settings` (`key`, `value`) VALUES (?, ?)")) {
            insert.setString(1, key);
            insert.setString(2, value);
            return insert.executeUpdate() == 1;
        }
    }

    public static int maxPerUser() {
        return Emulator.getConfig().getInt(CONFIG_MAX, DEFAULT_MAX);
    }

    public static int price() {
        return Emulator.getConfig().getInt(CONFIG_PRICE, 0);
    }

    public static int currencyType() {
        return Emulator.getConfig().getInt(CONFIG_CURRENCY, CURRENCY_CREDITS);
    }

    public static String directory() {
        return Emulator.getConfig().getValue(CONFIG_DIR, "");
    }

    public static boolean isCustomBadgeId(String badgeId) {
        return badgeId != null && ID_PATTERN.matcher(badgeId).matches();
    }

    public static List<CustomBadge> listForUser(int userId) {
        List<CustomBadge> result = new ArrayList<CustomBadge>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM `" + TABLE + "` WHERE `user_id` = ? ORDER BY `date_created` ASC")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) result.add(new CustomBadge(set));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not list the custom badges of user {}", userId, e);
        }

        return result;
    }

    /** badgeId -> {name, description} for every custom badge in the hotel: the client injects them as badge_name_/badge_desc_ texts. */
    public static List<CustomBadge> listAll() {
        List<CustomBadge> result = new ArrayList<CustomBadge>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             Statement statement = connection.createStatement();
             ResultSet set = statement.executeQuery("SELECT * FROM `" + TABLE + "`")) {
            while (set.next()) result.add(new CustomBadge(set));
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not list the custom badge texts", e);
        }

        return result;
    }

    static CustomBadge getByBadgeId(String badgeId) {
        if (badgeId == null || badgeId.isEmpty()) return null;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM `" + TABLE + "` WHERE `badge_id` = ? LIMIT 1")) {
            statement.setString(1, badgeId);

            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) return new CustomBadge(set);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load custom badge {}", badgeId, e);
        }

        return null;
    }

    static int countForUser(int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM `" + TABLE + "` WHERE `user_id` = ?")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) return set.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not count the custom badges of user {}", userId, e);
        }

        return 0;
    }

    public static CustomBadge create(Habbo habbo, String name, String description, byte[] png) throws CustomBadgeException {
        int userId = habbo.getHabboInfo().getId();
        enforceRateLimit(userId);

        synchronized (lockFor(userId)) {
            if (countForUser(userId) >= maxPerUser()) {
                throw new CustomBadgeException("limit_reached", "Maximum of " + maxPerUser() + " custom badges reached.");
            }

            BufferedImage image = CustomBadgeFile.decode(png);
            String directory = requireDirectory();
            charge(habbo);

            String badgeId = generateBadgeId();
            int now = Emulator.getIntUnixTimestamp();
            String safeName = sanitize(name, 64);
            String safeDescription = sanitize(description, 255);

            try {
                CustomBadgeFile.write(directory, badgeId, image);
            } catch (IOException e) {
                refund(habbo);
                LOGGER.error("Olympus UI -> could not write custom badge {} to {}", badgeId, directory, e);
                throw new CustomBadgeException("write_failed", "Could not save the badge file.");
            }

            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "INSERT INTO `" + TABLE + "` (`user_id`, `badge_id`, `badge_name`, `badge_description`, `date_created`, `date_edit`) VALUES (?, ?, ?, ?, ?, ?)",
                         Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, userId);
                statement.setString(2, badgeId);
                statement.setString(3, safeName);
                statement.setString(4, safeDescription);
                statement.setInt(5, now);
                statement.setInt(6, now);
                statement.executeUpdate();

                int id = 0;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (keys.next()) id = keys.getInt(1);
                }

                BadgesComponent.createBadge(badgeId, habbo);
                habbo.getClient().sendResponse(new InventoryBadgesComposer(habbo));
                LOGGER.info("Olympus UI -> custom badge {} created by {}", badgeId, habbo.getHabboInfo().getUsername());

                return new CustomBadge(id, userId, badgeId, safeName, safeDescription, now, now);
            } catch (SQLException e) {
                CustomBadgeFile.delete(directory, badgeId);
                refund(habbo);
                LOGGER.error("Olympus UI -> could not insert custom badge {} for user {}", badgeId, userId, e);
                throw new CustomBadgeException("db_error", "Could not save the badge.");
            }
        }
    }

    public static CustomBadge update(Habbo habbo, String oldBadgeId, String name, String description, byte[] png) throws CustomBadgeException {
        int userId = habbo.getHabboInfo().getId();
        enforceRateLimit(userId);

        synchronized (lockFor(userId)) {
            CustomBadge existing = getByBadgeId(oldBadgeId);
            if (existing == null || existing.userId != userId) throw new CustomBadgeException("not_found", "Badge not found.");

            BufferedImage image = CustomBadgeFile.decode(png);
            String directory = requireDirectory();
            String newBadgeId = generateBadgeId();
            int now = Emulator.getIntUnixTimestamp();
            String safeName = sanitize(name, 64);
            String safeDescription = sanitize(description, 255);

            try {
                CustomBadgeFile.write(directory, newBadgeId, image);
            } catch (IOException e) {
                LOGGER.error("Olympus UI -> could not write custom badge {} to {}", newBadgeId, directory, e);
                throw new CustomBadgeException("write_failed", "Could not save the badge file.");
            }

            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE `" + TABLE + "` SET `badge_id` = ?, `badge_name` = ?, `badge_description` = ?, `date_edit` = ? WHERE `id` = ?")) {
                    statement.setString(1, newBadgeId);
                    statement.setString(2, safeName);
                    statement.setString(3, safeDescription);
                    statement.setInt(4, now);
                    statement.setInt(5, existing.id);
                    statement.executeUpdate();
                }
                try (PreparedStatement statement = connection.prepareStatement("UPDATE `users_badges` SET `badge_code` = ? WHERE `badge_code` = ?")) {
                    statement.setString(1, newBadgeId);
                    statement.setString(2, oldBadgeId);
                    statement.executeUpdate();
                }
            } catch (SQLException e) {
                CustomBadgeFile.delete(directory, newBadgeId);
                LOGGER.error("Olympus UI -> could not update custom badge {}", oldBadgeId, e);
                throw new CustomBadgeException("db_error", "Could not update the badge.");
            }

            HabboBadge worn = habbo.getInventory().getBadgesComponent().getBadge(oldBadgeId);
            if (worn != null) worn.setCode(newBadgeId);
            habbo.getClient().sendResponse(new InventoryBadgesComposer(habbo));
            CustomBadgeFile.delete(directory, oldBadgeId);

            return new CustomBadge(existing.id, userId, newBadgeId, safeName, safeDescription, existing.dateCreated, now);
        }
    }

    public static void delete(Habbo habbo, String badgeId) throws CustomBadgeException {
        int userId = habbo.getHabboInfo().getId();
        enforceRateLimit(userId);

        synchronized (lockFor(userId)) {
            CustomBadge existing = getByBadgeId(badgeId);
            if (existing == null || existing.userId != userId) throw new CustomBadgeException("not_found", "Badge not found.");

            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                 PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + TABLE + "` WHERE `id` = ?")) {
                statement.setInt(1, existing.id);
                statement.executeUpdate();
            } catch (SQLException e) {
                LOGGER.error("Olympus UI -> could not delete custom badge {}", badgeId, e);
                throw new CustomBadgeException("db_error", "Could not delete the badge.");
            }

            BadgesComponent.deleteBadge(userId, badgeId);
            habbo.getInventory().getBadgesComponent().removeBadge(badgeId);
            habbo.getClient().sendResponse(new InventoryBadgesComposer(habbo));
            CustomBadgeFile.delete(directory(), badgeId);
        }
    }

    private static String requireDirectory() throws CustomBadgeException {
        String directory = directory();

        if (directory.isEmpty()) {
            LOGGER.error("Olympus UI -> {} is not set in emulator_settings, custom badges cannot be stored", CONFIG_DIR);
            throw new CustomBadgeException("not_configured", "Custom badge storage is not configured.");
        }

        return directory;
    }

    private static void charge(Habbo habbo) throws CustomBadgeException {
        int price = price();
        if (price <= 0) return;

        int currency = currencyType();

        if (currency == CURRENCY_CREDITS) {
            if (habbo.getHabboInfo().getCredits() < price) throw new CustomBadgeException("insufficient_funds", "You don't have enough credits (need " + price + ").");
            habbo.giveCredits(-price);
            return;
        }

        if (habbo.getHabboInfo().getCurrencyAmount(currency) < price) throw new CustomBadgeException("insufficient_funds", "You don't have enough of that currency (need " + price + ").");
        habbo.givePoints(currency, -price);
    }

    private static void refund(Habbo habbo) {
        int price = price();
        if (price <= 0) return;

        int currency = currencyType();
        if (currency == CURRENCY_CREDITS) habbo.giveCredits(price);
        else habbo.givePoints(currency, price);
    }

    private static Object lockFor(int userId) {
        Object lock = USER_LOCKS.get(userId);

        if (lock == null) {
            Object fresh = new Object();
            lock = USER_LOCKS.putIfAbsent(userId, fresh);
            if (lock == null) lock = fresh;
        }

        return lock;
    }

    private static void enforceRateLimit(int userId) throws CustomBadgeException {
        long now = System.currentTimeMillis();
        long[] bucket = RATE_BUCKETS.get(userId);

        if (bucket == null) {
            long[] fresh = new long[RATE_LIMIT_OPS];
            bucket = RATE_BUCKETS.putIfAbsent(userId, fresh);
            if (bucket == null) bucket = fresh;
        }

        synchronized (bucket) {
            int oldestIndex = 0;

            for (int i = 1; i < bucket.length; i++) {
                if (bucket[i] < bucket[oldestIndex]) oldestIndex = i;
            }

            if (bucket[oldestIndex] > now - RATE_LIMIT_WINDOW_MS) {
                throw new CustomBadgeException("rate_limited", "Too many badge operations. Try again in a moment.");
            }

            bucket[oldestIndex] = now;
        }
    }

    static String generateBadgeId() {
        long timestamp = System.currentTimeMillis() / 1000L;

        for (int attempt = 0; attempt < 8; attempt++) {
            StringBuilder suffix = new StringBuilder(ID_SUFFIX_LENGTH);
            for (int i = 0; i < ID_SUFFIX_LENGTH; i++) suffix.append(ID_ALPHABET[RANDOM.nextInt(ID_ALPHABET.length)]);

            String candidate = "CUST" + suffix + "-" + timestamp;
            if (getByBadgeId(candidate) == null) return candidate;
            timestamp++;
        }

        throw new IllegalStateException("could not allocate a unique custom badge id");
    }

    public static String sanitize(String value, int maxLength) {
        if (value == null) return "";

        StringBuilder out = new StringBuilder(Math.min(value.length(), maxLength));

        for (int i = 0; i < value.length() && out.length() < maxLength; i++) {
            char c = value.charAt(i);
            if (c < 0x20 || c == 0x7F) continue;
            out.append(c);
        }

        return out.toString().trim();
    }
}
