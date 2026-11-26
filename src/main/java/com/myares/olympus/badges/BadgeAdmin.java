package com.myares.olympus.badges;

import com.eu.habbo.Emulator;
import com.myares.olympus.custombadges.CustomBadgeException;
import com.myares.olympus.custombadges.CustomBadgeFile;
import com.myares.olympus.custombadges.CustomBadges;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.regex.Pattern;

/**
 * Staff badge manager (9380-9382 in, 9380-9381 out): every badge of the hotel page by page, with its
 * code, owner count and rarity. A rarity picked here is stored in {@code olympus_badge_rarity} and
 * replaces the one computed from the owner count, in the leaderboard and in the badge display furni
 * alike. The badges are the gifs of the stock badge folder ({@code olympus.badges.custom.dir}) plus
 * any code players own without a file; an upload goes through the custom badge pipeline.
 */
public final class BadgeAdmin {
    private static final Logger LOGGER = LoggerFactory.getLogger(BadgeAdmin.class);

    public static final int REQUEST_PAGE = 9380;
    public static final int SET_RARITY = 9381;
    public static final int UPLOAD = 9382;
    public static final int PAGE = 9380;
    public static final int RESULT = 9381;

    public static final int ACTION_RARITY = 0;
    public static final int ACTION_UPLOAD = 1;

    public static final String PERMISSION = "acc_badges_manage";
    public static final String TABLE = "olympus_badge_rarity";

    public static final String FILTER_ALL = "";
    public static final String FILTER_MANUAL = "manual";
    public static final String FILTER_OWNED = "owned";

    public static final int PAGE_SIZE = 60;

    private static final String SEED_PERMISSION = "acc_housekeeping";
    private static final int MAX_QUERY_LENGTH = 64;
    private static final long FILES_TTL_MS = 60_000L;
    private static final String GIF = ".gif";

    /* users_badges.badge_code is a VARCHAR(32). */
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_]{1,32}$");
    private static final Comparator<String> CODE_ORDER = String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder());

    public static final class Entry {
        public final String badgeCode;
        public final int ownerCount;
        public final String autoRarity;
        public final String manualRarity;

        Entry(String badgeCode, int ownerCount, String autoRarity, String manualRarity) {
            this.badgeCode = badgeCode;
            this.ownerCount = ownerCount;
            this.autoRarity = autoRarity;
            this.manualRarity = manualRarity;
        }
    }

    public static final class Page {
        public final String query;
        public final String filter;
        public final int page;
        public final int pages;
        public final int total;
        public final List<Entry> entries;

        Page(String query, String filter, int page, int pages, int total, List<Entry> entries) {
            this.query = query;
            this.filter = filter;
            this.page = page;
            this.pages = pages;
            this.total = total;
            this.entries = entries;
        }
    }

    private static final class FileList {
        final List<String> codes;
        final Set<String> exact;
        final Set<String> lower;
        final long readAt = System.currentTimeMillis();

        FileList(List<String> codes) {
            this.codes = codes;
            this.exact = new HashSet<>(codes);
            this.lower = new HashSet<>();
            for (String code : codes) this.lower.add(code.toLowerCase(Locale.ROOT));
        }
    }

    private static volatile Map<String, String> manual;
    private static volatile FileList files;

    private BadgeAdmin() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + TABLE + "` ("
                        + "`badge_code` VARCHAR(64) NOT NULL PRIMARY KEY, "
                        + "`rarity` VARCHAR(16) NOT NULL, "
                        + "`updated_by` INT NOT NULL DEFAULT 0, "
                        + "`updated_at` INT NOT NULL DEFAULT 0"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }

            seedPermission(connection);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the badge manager", e);
        }
    }

    private static void seedPermission(Connection connection) throws SQLException {
        if (SchemaSupport.columnExists(connection, "permissions", PERMISSION)) return;

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE `permissions` ADD COLUMN `" + PERMISSION + "` ENUM('0','1') NOT NULL DEFAULT '0'");

            if (SchemaSupport.columnExists(connection, "permissions", SEED_PERMISSION)) {
                statement.executeUpdate("UPDATE `permissions` SET `" + PERMISSION + "` = '1' WHERE `" + SEED_PERMISSION + "` <> '0'");
            }
        }

        Emulator.getGameEnvironment().getPermissionsManager().reload();
        LOGGER.info("Olympus UI -> permissions.{} added, seeded from {}.", PERMISSION, SEED_PERMISSION);
    }

    public static boolean isRarity(String rarity) {
        return rarity != null && Arrays.asList(BadgeLeaderboard.RARITIES).contains(rarity);
    }

    public static boolean isValidCode(String code) {
        return code != null && CODE_PATTERN.matcher(code).matches();
    }

    public static boolean uploadEnabled() {
        return isUsableDirectory(CustomBadges.directory());
    }

    /* The folder is read on the machine the emulator runs on. A path carried over from another one
       (a Windows path in a database moved to a Linux host) would be created as a stray folder there,
       and the upload would answer with a badge no client can download. */
    public static boolean isUsableDirectory(String directory) {
        if (directory == null || directory.isEmpty()) return false;

        try {
            Path path = Paths.get(directory);

            return Files.isDirectory(path) && Files.isWritable(path);
        } catch (InvalidPathException e) {
            return false;
        }
    }

    /** Badge code -> rarity picked by the staff. Kept in memory: every badge lookup of the hotel reads it. */
    public static Map<String, String> manualRarities() {
        Map<String, String> current = manual;
        if (current != null) return current;

        synchronized (BadgeAdmin.class) {
            current = manual;
            if (current != null) return current;

            Map<String, String> loaded = new HashMap<>();

            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                 Statement statement = connection.createStatement();
                 ResultSet set = statement.executeQuery("SELECT `badge_code`, `rarity` FROM `" + TABLE + "`")) {
                while (set.next()) {
                    if (isRarity(set.getString("rarity"))) loaded.put(set.getString("badge_code"), set.getString("rarity"));
                }
            } catch (SQLException e) {
                LOGGER.error("Olympus UI -> could not load the manual badge rarities", e);
                // Not kept: the next lookup reads the table again instead of hiding the staff's choices until a restart.
                return Collections.emptyMap();
            }

            current = Collections.unmodifiableMap(loaded);
            manual = current;
            return current;
        }
    }

    public static String manualRarity(String badgeCode) {
        return manualRarities().get(badgeCode);
    }

    /** An empty rarity removes the manual one, so the badge goes back to its owner count. */
    public static String setRarity(int userId, String badgeCode, String rarity) throws CustomBadgeException {
        String code = badgeCode == null ? "" : badgeCode.trim();
        String tier = rarity == null ? "" : rarity.trim();

        if (!tier.isEmpty() && !isRarity(tier)) throw new CustomBadgeException("invalid_rarity", "Unknown rarity.");
        if (code.isEmpty() || !isKnown(code)) throw new CustomBadgeException("unknown_badge", "Unknown badge code.");

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (tier.isEmpty()) {
                try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + TABLE + "` WHERE `badge_code` = ?")) {
                    statement.setString(1, code);
                    statement.executeUpdate();
                }
            } else {
                try (PreparedStatement statement = connection.prepareStatement("INSERT INTO `" + TABLE + "` (`badge_code`, `rarity`, `updated_by`, `updated_at`) VALUES (?, ?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE `rarity` = VALUES(`rarity`), `updated_by` = VALUES(`updated_by`), `updated_at` = VALUES(`updated_at`)")) {
                    statement.setString(1, code);
                    statement.setString(2, tier);
                    statement.setInt(3, userId);
                    statement.setInt(4, Emulator.getIntUnixTimestamp());
                    statement.executeUpdate();
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save the rarity of badge {}", code, e);
            throw new CustomBadgeException("database", "The rarity could not be saved.");
        }

        // Read again on the next lookup: patching a copy that failed to load would keep only this badge.
        // Under the lock, so a load that started before the write cannot put its older copy back.
        synchronized (BadgeAdmin.class) {
            manual = null;
        }

        BadgeLeaderboard.invalidate();
        LOGGER.info("Olympus UI -> badge {} rarity set to '{}' by user {}", code, tier, userId);
        return tier;
    }

    public static String upload(int userId, String badgeCode, byte[] png) throws CustomBadgeException {
        if (!uploadEnabled()) {
            throw new CustomBadgeException("not_configured", "The badge folder is not set or not writable on this host (" + CustomBadges.CONFIG_DIR + ").");
        }

        String code = store(CustomBadges.directory(), fileList().lower, badgeCode, png);

        files = null;
        LOGGER.info("Olympus UI -> badge {} uploaded by user {}", code, userId);
        return code;
    }

    static String store(String directory, Set<String> takenLower, String badgeCode, byte[] png) throws CustomBadgeException {
        String code = badgeCode == null ? "" : badgeCode.trim();

        if (!isValidCode(code)) {
            throw new CustomBadgeException("invalid_code", "A badge code takes letters, digits and underscores, 32 at most.");
        }
        if (takenLower.contains(code.toLowerCase(Locale.ROOT)) || Files.exists(Paths.get(directory).resolve(code + GIF))) {
            throw new CustomBadgeException("code_taken", "A badge with this code already exists.");
        }

        BufferedImage image = CustomBadgeFile.decode(png);

        try {
            CustomBadgeFile.write(directory, code, image);
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> could not write badge {} into {}", code, directory, e);
            throw new CustomBadgeException("write_failed", "The badge image could not be written.");
        }

        return code;
    }

    public static Page page(String query, String filter, int page) {
        FileList list = fileList();
        Map<String, Integer> owners = owners();
        Map<String, String> rarities = manualRarities();

        Set<String> others = new HashSet<>(owners.keySet());
        others.addAll(rarities.keySet());

        return page(mergeCodes(list.codes, list.exact, others), owners, rarities, BadgeLeaderboard::rarityFor, query, filter, page);
    }

    static Page page(List<String> codes, Map<String, Integer> owners, Map<String, String> rarities, IntFunction<String> autoRarity,
                     String query, String filter, int page) {
        String needle = CustomBadges.sanitize(query, MAX_QUERY_LENGTH);
        String lowerNeedle = needle.toLowerCase(Locale.ROOT);
        String mode = FILTER_MANUAL.equals(filter) || FILTER_OWNED.equals(filter) ? filter : FILTER_ALL;

        List<String> matches = new ArrayList<>();

        for (String code : codes) {
            if (!lowerNeedle.isEmpty() && !code.toLowerCase(Locale.ROOT).contains(lowerNeedle)) continue;
            if (FILTER_MANUAL.equals(mode) && !rarities.containsKey(code)) continue;
            if (FILTER_OWNED.equals(mode) && owners.getOrDefault(code, 0) <= 0) continue;

            matches.add(code);
        }

        int pages = Math.max(1, (matches.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int index = Math.min(Math.max(page, 0), pages - 1);
        List<Entry> entries = new ArrayList<>(PAGE_SIZE);

        for (String code : matches.subList(Math.min(matches.size(), index * PAGE_SIZE), Math.min(matches.size(), (index + 1) * PAGE_SIZE))) {
            int count = owners.getOrDefault(code, 0);
            entries.add(new Entry(code, count, count > 0 ? autoRarity.apply(count) : "", rarities.getOrDefault(code, "")));
        }

        return new Page(needle, mode, index, pages, matches.size(), entries);
    }

    static List<String> mergeCodes(List<String> sortedFiles, Set<String> fileCodes, Set<String> others) {
        List<String> missing = new ArrayList<>();

        for (String code : others) {
            if (!fileCodes.contains(code)) missing.add(code);
        }

        if (missing.isEmpty()) return sortedFiles;

        List<String> merged = new ArrayList<>(sortedFiles.size() + missing.size());
        merged.addAll(sortedFiles);
        merged.addAll(missing);
        merged.sort(CODE_ORDER);
        return merged;
    }

    static List<String> listCodes(Path directory) throws IOException {
        List<String> codes = new ArrayList<>();

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "*" + GIF)) {
            for (Path file : stream) {
                String name = file.getFileName().toString();
                codes.add(name.substring(0, name.length() - GIF.length()));
            }
        }

        codes.sort(CODE_ORDER);
        return codes;
    }

    private static boolean isKnown(String code) {
        return fileList().exact.contains(code) || owners().containsKey(code) || manualRarities().containsKey(code);
    }

    private static Map<String, Integer> owners() {
        Map<String, Integer> owners = new HashMap<>();
        for (BadgeLeaderboard.Stat stat : BadgeLeaderboard.snapshot().badgeStats) owners.put(stat.badgeCode, stat.ownerCount);
        return owners;
    }

    /* Listing ~25k files costs a directory scan: reuse it for a minute, drop it after an upload. */
    private static FileList fileList() {
        FileList current = files;
        if (current != null && System.currentTimeMillis() - current.readAt < FILES_TTL_MS) return current;

        synchronized (BadgeAdmin.class) {
            current = files;
            if (current != null && System.currentTimeMillis() - current.readAt < FILES_TTL_MS) return current;

            List<String> codes = Collections.emptyList();
            String directory = CustomBadges.directory();

            if (!directory.isEmpty()) {
                try {
                    codes = listCodes(Paths.get(directory));
                } catch (IOException | InvalidPathException e) {
                    LOGGER.error("Olympus UI -> could not list the badge folder {}", directory, e);
                }
            }

            current = new FileList(codes);
            files = current;
            return current;
        }
    }
}
