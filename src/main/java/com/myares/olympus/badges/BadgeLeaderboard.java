package com.myares.olympus.badges;

import com.eu.habbo.Emulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Badge leaderboard (9370 both ways): total badges, achievement level and one board per rarity tier,
 * built from {@code users_badges} / {@code users_settings} and cached for a few minutes. Rarity tiers
 * by owner count: unique = 1, then mythical / legendary / epic / rare up to the configured maximums,
 * common beyond; a rarity the staff picked in the badge manager wins over the owner count. Ranks only
 * players that still exist, since {@code users_badges} keeps rows of deleted accounts.
 */
public final class BadgeLeaderboard {
    private static final Logger LOGGER = LoggerFactory.getLogger(BadgeLeaderboard.class);

    public static final int GET_BADGE_LEADERBOARD = 9370;
    public static final int BADGE_LEADERBOARD = 9370;

    public static final String[] RARITIES = {"common", "rare", "epic", "legendary", "mythical", "unique"};

    private static final int USERS_CHUNK = 500;

    public static final class Stat {
        public final String badgeCode;
        public final int ownerCount;
        public final String rarity;

        Stat(String badgeCode, int ownerCount, String rarity) {
            this.badgeCode = badgeCode;
            this.ownerCount = ownerCount;
            this.rarity = rarity;
        }
    }

    public static final class Entry {
        public final int userId;
        public final String username;
        public final String figure;
        public final int score;
        public final int rank;

        Entry(int userId, String username, String figure, int score, int rank) {
            this.userId = userId;
            this.username = username;
            this.figure = figure;
            this.score = score;
            this.rank = rank;
        }
    }

    public static final class Board {
        public final List<Entry> entries;
        public final int totalPlayers;
        private final Map<Integer, Entry> byUser;

        Board(List<Entry> entries, int totalPlayers, Map<Integer, Entry> byUser) {
            this.entries = entries;
            this.totalPlayers = totalPlayers;
            this.byUser = byUser;
        }

        public Entry viewerEntry(int userId) {
            return this.byUser.get(userId);
        }
    }

    public static final class Snapshot {
        public final List<Stat> badgeStats;
        public final int[] thresholds;
        public final Board totalBadges;
        public final Board achievementLevel;
        public final Board[] rarity;
        final long builtAt;

        Snapshot(List<Stat> badgeStats, int[] thresholds, Board totalBadges, Board achievementLevel, Board[] rarity) {
            this.badgeStats = badgeStats;
            this.thresholds = thresholds;
            this.totalBadges = totalBadges;
            this.achievementLevel = achievementLevel;
            this.rarity = rarity;
            this.builtAt = System.currentTimeMillis();
        }
    }

    private static final class User {
        final String username;
        final String figure;

        User(String username, String figure) {
            this.username = username;
            this.figure = figure;
        }
    }

    private static volatile Snapshot cached;

    private BadgeLeaderboard() {
    }

    public static Snapshot snapshot() {
        Snapshot current = cached;
        long ttl = Math.max(0, Emulator.getConfig().getInt("olympus.badge_leaderboard.cache_seconds", 300)) * 1000L;

        if (current != null && System.currentTimeMillis() - current.builtAt < ttl) return current;

        synchronized (BadgeLeaderboard.class) {
            current = cached;
            if (current != null && System.currentTimeMillis() - current.builtAt < ttl) return current;

            try {
                current = build();
            } catch (SQLException e) {
                LOGGER.error("Olympus UI -> could not build the badge leaderboard", e);
                // Not cached: an empty board kept for the whole TTL would report every badge as unknown.
                return current != null ? current : empty();
            }

            cached = current;
            return current;
        }
    }

    public static void invalidate() {
        cached = null;
    }

    static String rarityFor(int owners) {
        if (owners <= 1) return "unique";
        if (owners <= maxOwners("mythical", 2)) return "mythical";
        if (owners <= maxOwners("legendary", 3)) return "legendary";
        if (owners <= maxOwners("epic", 10)) return "epic";
        if (owners <= maxOwners("rare", 50)) return "rare";
        return "common";
    }

    static int maxOwners(String tier, int fallback) {
        return Emulator.getConfig().getInt("olympus.badge_leaderboard.rarity." + tier + "_max_owners", fallback);
    }

    private static int[] thresholds() {
        return new int[]{
                maxOwners("rare", 50) + 1,
                maxOwners("epic", 10) + 1,
                maxOwners("legendary", 3) + 1,
                maxOwners("mythical", 2) + 1,
                2,
                1
        };
    }

    private static Snapshot empty() {
        Board none = new Board(Collections.emptyList(), 0, Collections.emptyMap());
        Board[] rarity = new Board[RARITIES.length];
        java.util.Arrays.fill(rarity, none);
        return new Snapshot(Collections.emptyList(), thresholds(), none, none, rarity);
    }

    private static Snapshot build() throws SQLException {
        int limit = Math.max(1, Emulator.getConfig().getInt("olympus.badge_leaderboard.entries_per_board", 100));

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            List<Stat> badgeStats = new ArrayList<>();
            Map<String, String> rarityByCode = new HashMap<>();
            Map<String, String> manual = BadgeAdmin.manualRarities();

            try (Statement statement = connection.createStatement();
                 ResultSet set = statement.executeQuery("SELECT badge_code, COUNT(DISTINCT user_id) AS owner_count FROM users_badges WHERE badge_code <> '' GROUP BY badge_code")) {
                while (set.next()) {
                    String code = set.getString("badge_code");
                    int owners = set.getInt("owner_count");
                    String rarity = manual.getOrDefault(code, rarityFor(owners));
                    rarityByCode.put(code, rarity);
                    badgeStats.add(new Stat(code, owners, rarity));
                }
            }

            /* A badge nobody owns yet still shows the rarity the staff gave it. */
            for (Map.Entry<String, String> picked : manual.entrySet()) {
                if (!rarityByCode.containsKey(picked.getKey())) badgeStats.add(new Stat(picked.getKey(), 0, picked.getValue()));
            }

            Map<Integer, Integer> totalBadges = new HashMap<>();
            try (Statement statement = connection.createStatement();
                 ResultSet set = statement.executeQuery("SELECT user_id, COUNT(DISTINCT badge_code) AS score FROM users_badges WHERE badge_code <> '' GROUP BY user_id")) {
                while (set.next()) totalBadges.put(set.getInt("user_id"), set.getInt("score"));
            }

            Map<Integer, Integer> achievementLevel = new HashMap<>();
            try (Statement statement = connection.createStatement();
                 ResultSet set = statement.executeQuery("SELECT user_id, achievement_score FROM users_settings WHERE achievement_score > 0")) {
                while (set.next()) achievementLevel.put(set.getInt("user_id"), set.getInt("achievement_score"));
            }

            Map<String, Map<Integer, Integer>> rarityScores = new HashMap<>();
            for (String rarity : RARITIES) rarityScores.put(rarity, new HashMap<>());

            try (Statement statement = connection.createStatement();
                 ResultSet set = statement.executeQuery("SELECT DISTINCT user_id, badge_code FROM users_badges WHERE badge_code <> ''")) {
                while (set.next()) {
                    String rarity = rarityByCode.getOrDefault(set.getString("badge_code"), "common");
                    rarityScores.get(rarity).merge(set.getInt("user_id"), 1, Integer::sum);
                }
            }

            Set<Integer> userIds = new HashSet<>(totalBadges.keySet());
            userIds.addAll(achievementLevel.keySet());
            Map<Integer, User> users = loadUsers(connection, userIds);

            Board[] rarity = new Board[RARITIES.length];
            for (int i = 0; i < RARITIES.length; i++) rarity[i] = board(rarityScores.get(RARITIES[i]), users, limit);

            return new Snapshot(badgeStats, thresholds(), board(totalBadges, users, limit), board(achievementLevel, users, limit), rarity);
        }
    }

    private static Map<Integer, User> loadUsers(Connection connection, Set<Integer> ids) throws SQLException {
        Map<Integer, User> users = new HashMap<>();
        List<Integer> pending = new ArrayList<>(ids);

        for (int start = 0; start < pending.size(); start += USERS_CHUNK) {
            List<Integer> chunk = pending.subList(start, Math.min(pending.size(), start + USERS_CHUNK));
            StringBuilder sql = new StringBuilder("SELECT id, username, look FROM users WHERE id IN (");
            for (int i = 0; i < chunk.size(); i++) sql.append(i == 0 ? "?" : ",?");
            sql.append(')');

            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                for (int i = 0; i < chunk.size(); i++) statement.setInt(i + 1, chunk.get(i));
                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) users.put(set.getInt("id"), new User(set.getString("username"), set.getString("look")));
                }
            }
        }

        return users;
    }

    private static Board board(Map<Integer, Integer> scores, Map<Integer, User> users, int limit) {
        List<Integer> ranked = new ArrayList<>();
        for (Map.Entry<Integer, Integer> score : scores.entrySet()) {
            if (score.getValue() > 0 && users.containsKey(score.getKey())) ranked.add(score.getKey());
        }

        ranked.sort((a, b) -> {
            int byScore = Integer.compare(scores.get(b), scores.get(a));
            return byScore != 0 ? byScore : Integer.compare(a, b);
        });

        Map<Integer, Entry> byUser = new HashMap<>();
        List<Entry> entries = new ArrayList<>(Math.min(limit, ranked.size()));

        for (int i = 0; i < ranked.size(); i++) {
            int userId = ranked.get(i);
            User user = users.get(userId);
            Entry entry = new Entry(userId, user.username, user.figure, scores.get(userId), i + 1);
            byUser.put(userId, entry);
            if (i < limit) entries.add(entry);
        }

        return new Board(entries, ranked.size(), byUser);
    }
}
