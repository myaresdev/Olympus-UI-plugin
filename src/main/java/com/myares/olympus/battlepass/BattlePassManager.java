package com.myares.olympus.battlepass;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.Item;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Daily logins, time spent online and the season's tasks feed one XP counter; tiers unlock
 * as the counter grows and the server hands out each reward exactly once.
 * XP is derived, never stored: login_days * xp_per_login + online_hours * xp_per_hour
 * + the points of every task level reached.
 */
public class BattlePassManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(BattlePassManager.class);

    public static final int REQUEST_BATTLE_PASS = 4820;
    public static final int CLAIM_BATTLE_PASS_TIER = 4821;
    public static final int BATTLE_PASS = 4822;
    public static final int REQUEST_BATTLE_PASS_ADMIN = 4823;
    public static final int SAVE_BATTLE_PASS_SEASON = 4824;
    public static final int SAVE_BATTLE_PASS_TIERS = 4825;
    public static final int SAVE_BATTLE_PASS_TASKS = 4826;
    public static final int BATTLE_PASS_ADMIN = 4827;

    /* Ranks holding it edit seasons, rewards and tasks from the client. */
    public static final String PERMISSION_MANAGE = "acc_battlepass_manage";

    static final String CONFIG_XP_PER_LOGIN = "olympus.battlepass.xp_per_login";
    static final String CONFIG_XP_PER_HOUR = "olympus.battlepass.xp_per_hour";
    static final int DEFAULT_XP_PER_LOGIN = 100;
    static final int DEFAULT_XP_PER_HOUR = 60;

    /* Every chat line asks which tasks are running: the season is re-read at most this often. */
    private static final long TRACKED_SEASON_MS = 30_000;

    private static volatile BattlePassManager instance;

    public static BattlePassManager get() {
        BattlePassManager current = instance;

        if (current == null) {
            synchronized (BattlePassManager.class) {
                current = instance;
                if (current == null) {
                    current = new BattlePassManager();
                    instance = current;
                }
            }
        }

        return current;
    }

    private static final class TrackedSeason {
        final BattlePassSeason season;
        final long loadedAt;

        TrackedSeason(BattlePassSeason season, long loadedAt) {
            this.season = season;
            this.loadedAt = loadedAt;
        }
    }

    private final ConcurrentHashMap<Integer, Long> sessionStarts = new ConcurrentHashMap<>();
    /* Per online user, a copy of the task counters: a finished task stops writing to the database. */
    private final ConcurrentHashMap<Integer, ConcurrentHashMap<Integer, Integer>> taskCounters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Set<Integer>> visitedRooms = new ConcurrentHashMap<>();
    private volatile TrackedSeason trackedSeason;

    public int getXpPerLogin() {
        return Emulator.getConfig().getInt(CONFIG_XP_PER_LOGIN, DEFAULT_XP_PER_LOGIN);
    }

    public int getXpPerHour() {
        return Emulator.getConfig().getInt(CONFIG_XP_PER_HOUR, DEFAULT_XP_PER_HOUR);
    }

    /* A plugin (re)loaded at runtime missed the login of everyone already online. */
    public void trackOnlineUsers() {
        long now = System.currentTimeMillis();

        for (Habbo habbo : Emulator.getGameEnvironment().getHabboManager().getOnlineHabbos().values()) {
            sessionStarts.putIfAbsent(habbo.getHabboInfo().getId(), now);
        }
    }

    public void onLogin(Habbo habbo) {
        int userId = habbo.getHabboInfo().getId();
        sessionStarts.put(userId, System.currentTimeMillis());

        BattlePassSeason season = getActiveSeason();
        if (season == null) return;

        int today = (int) LocalDate.now().toEpochDay();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `olympus_battlepass_progress` (`user_id`, `season_id`, `login_days`, `last_login_day`, `online_seconds`) VALUES (?, ?, 1, ?, 0) "
                             + "ON DUPLICATE KEY UPDATE `login_days` = `login_days` + IF(`last_login_day` < VALUES(`last_login_day`), 1, 0), "
                             + "`last_login_day` = GREATEST(`last_login_day`, VALUES(`last_login_day`))")) {
            statement.setInt(1, userId);
            statement.setInt(2, season.getId());
            statement.setInt(3, today);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not record the Battle Pass login of user {}", userId, e);
        }
    }

    public void onDisconnect(Habbo habbo) {
        int userId = habbo.getHabboInfo().getId();
        taskCounters.remove(userId);
        visitedRooms.remove(userId);

        Long start = sessionStarts.remove(userId);
        if (start == null) return;

        int seconds = (int) Math.max(0, (System.currentTimeMillis() - start) / 1000);
        if (seconds == 0) return;

        BattlePassSeason season = getActiveSeason();
        if (season == null) return;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `olympus_battlepass_progress` (`user_id`, `season_id`, `login_days`, `last_login_day`, `online_seconds`) VALUES (?, ?, 0, 0, ?) "
                             + "ON DUPLICATE KEY UPDATE `online_seconds` = `online_seconds` + VALUES(`online_seconds`)")) {
            statement.setInt(1, userId);
            statement.setInt(2, season.getId());
            statement.setInt(3, seconds);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not store the Battle Pass online time of user {}", userId, e);
        }
    }

    /* The same room entered twice in a session counts once, or walking in and out would finish the task. */
    public void onRoomEntered(Habbo habbo, int roomId) {
        if (habbo == null) return;

        Set<Integer> rooms = visitedRooms.computeIfAbsent(habbo.getHabboInfo().getId(), id -> ConcurrentHashMap.newKeySet());

        if (rooms.add(roomId)) trackTask(habbo, BattlePassTask.VISIT_ROOMS, 1);
    }

    /** Adds to the counter of every running task of this type, up to its last goal. */
    public void trackTask(Habbo habbo, String type, int amount) {
        if (habbo == null || amount <= 0 || !habbo.isOnline()) return;

        BattlePassSeason season = trackedSeason();
        if (season == null) return;

        int userId = habbo.getHabboInfo().getId();

        for (BattlePassTask task : season.getTasks()) {
            if (!task.getType().equals(type)) continue;

            int goal = task.maxGoal();
            ConcurrentHashMap<Integer, Integer> counters = taskCounters(userId);
            int current = counters.getOrDefault(task.getId(), 0);

            if (current >= goal) continue;

            if (storeTaskProgress(userId, task.getId(), amount, goal)) {
                counters.put(task.getId(), Math.min(goal, current + amount));
            }
        }
    }

    private ConcurrentHashMap<Integer, Integer> taskCounters(int userId) {
        ConcurrentHashMap<Integer, Integer> counters = taskCounters.get(userId);
        if (counters != null) return counters;

        ConcurrentHashMap<Integer, Integer> loaded = new ConcurrentHashMap<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT `task_id`, `progress` FROM `olympus_battlepass_task_progress` WHERE `user_id` = ?")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) loaded.put(set.getInt("task_id"), set.getInt("progress"));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the Battle Pass task counters of user {}", userId, e);
        }

        ConcurrentHashMap<Integer, Integer> previous = taskCounters.putIfAbsent(userId, loaded);

        return previous == null ? loaded : previous;
    }

    private boolean storeTaskProgress(int userId, int taskId, int amount, int goal) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `olympus_battlepass_task_progress` (`user_id`, `task_id`, `progress`) VALUES (?, ?, LEAST(?, ?)) "
                             + "ON DUPLICATE KEY UPDATE `progress` = LEAST(`progress` + ?, ?)")) {
            statement.setInt(1, userId);
            statement.setInt(2, taskId);
            statement.setInt(3, amount);
            statement.setInt(4, goal);
            statement.setInt(5, amount);
            statement.setInt(6, goal);
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not store the Battle Pass progress of user {} on task {}", userId, taskId, e);
            return false;
        }
    }

    private BattlePassSeason trackedSeason() {
        TrackedSeason current = trackedSeason;
        long now = System.currentTimeMillis();

        if (current == null || now - current.loadedAt > TRACKED_SEASON_MS) {
            current = new TrackedSeason(getActiveSeason(), now);
            trackedSeason = current;
        }

        return current.season;
    }

    /* After an edit the task list, its goals and even the counters (a task that changed type) may differ. */
    public void seasonsChanged() {
        trackedSeason = null;
        taskCounters.clear();
    }

    /* The premium track is a Habbo Club perk: the hotel has no other paid tier to hang it on. */
    public boolean isPremium(Habbo habbo) {
        return habbo.getHabboStats().hasActiveClub();
    }

    public void sendState(Habbo habbo) {
        BattlePassSeason season = getActiveSeason();

        if (season == null) {
            habbo.getClient().sendResponse(new BattlePassComposer(null, null, 0, 0, getXpPerLogin(), getXpPerHour(), false));
            return;
        }

        BattlePassProgress progress = getProgress(habbo.getHabboInfo().getId(), season.getId());
        int onlineSeconds = totalOnlineSeconds(habbo.getHabboInfo().getId(), progress);

        habbo.getClient().sendResponse(new BattlePassComposer(season, progress, totalXp(season, progress, onlineSeconds), onlineSeconds, getXpPerLogin(), getXpPerHour(), isPremium(habbo)));
    }

    public void sendAdmin(Habbo habbo, int result) {
        habbo.getClient().sendResponse(new BattlePassAdminComposer(result, BattlePassStore.allSeasons()));
    }

    /* Answers an editor save: the fresh lists with the outcome, then the pass as the editor's own user sees it. */
    public void finishEdit(Habbo habbo, boolean saved) {
        if (saved) seasonsChanged();

        sendAdmin(habbo, saved ? BattlePassAdminComposer.SAVED : BattlePassAdminComposer.REJECTED);
        sendState(habbo);
    }

    /** Hands out the tier's reward when the user has reached it and never claimed it before. */
    public boolean claim(Habbo habbo, int level, boolean premium) {
        BattlePassSeason season = getActiveSeason();
        if (season == null) return false;

        BattlePassTier tier = season.getTier(level, premium);
        if (tier == null) return false;
        if (tier.isPremium() && !isPremium(habbo)) return false;

        int userId = habbo.getHabboInfo().getId();
        BattlePassProgress progress = getProgress(userId, season.getId());

        if (progress.hasClaimed(tier.getId())) return false;
        if (totalXp(season, progress, totalOnlineSeconds(userId, progress)) < tier.getXpRequired()) return false;

        Item furni = BattlePassTier.REWARD_FURNI.equals(tier.getRewardType())
                ? Emulator.getGameEnvironment().getItemManager().getItem(tier.getData())
                : null;

        // Checked before the claim is written: a recorded claim with nothing handed out could never be claimed again.
        if (!tier.isDeliverable(furni != null)) {
            LOGGER.error("Olympus UI -> Battle Pass tier {} cannot be handed out (reward '{}', data '{}')", tier.getId(), tier.getRewardType(), tier.getData());
            return false;
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT IGNORE INTO `olympus_battlepass_claims` (`user_id`, `tier_id`, `claimed_at`) VALUES (?, ?, ?)")) {
            statement.setInt(1, userId);
            statement.setInt(2, tier.getId());
            statement.setInt(3, Emulator.getIntUnixTimestamp());

            // The primary key makes a double click, or two clients, claim only once.
            if (statement.executeUpdate() == 0) return false;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not record the Battle Pass claim of user {} tier {}", userId, tier.getId(), e);
            return false;
        }

        giveReward(habbo, tier, furni);
        return true;
    }

    private void giveReward(Habbo habbo, BattlePassTier tier, Item furni) {
        switch (tier.getRewardType()) {
            case BattlePassTier.REWARD_CREDITS:
                habbo.giveCredits(tier.getAmount());
                break;
            case BattlePassTier.REWARD_PIXELS:
                habbo.givePixels(tier.getAmount());
                break;
            case BattlePassTier.REWARD_POINTS:
                habbo.givePoints(tier.getPointsType(), tier.getAmount());
                break;
            case BattlePassTier.REWARD_BADGE:
                habbo.addBadge(tier.getData());
                break;
            case BattlePassTier.REWARD_FURNI:
                for (int i = 0; i < Math.max(1, tier.getAmount()); i++) {
                    HabboItem item = Emulator.getGameEnvironment().getItemManager().createItem(habbo.getHabboInfo().getId(), furni, 0, 0, "");
                    habbo.addFurniture(item);
                }
                break;
            default:
                throw new IllegalStateException("Battle Pass tier " + tier.getId() + " has reward type '" + tier.getRewardType() + "'");
        }
    }

    public int computeXp(int loginDays, int onlineSeconds) {
        return loginDays * getXpPerLogin() + (int) ((long) onlineSeconds * getXpPerHour() / 3600L);
    }

    private int totalXp(BattlePassSeason season, BattlePassProgress progress, int onlineSeconds) {
        return computeXp(progress.getLoginDays(), onlineSeconds) + progress.getTaskXp(season, onlineSeconds);
    }

    private int totalOnlineSeconds(int userId, BattlePassProgress progress) {
        Long start = sessionStarts.get(userId);
        int live = start == null ? 0 : (int) Math.max(0, (System.currentTimeMillis() - start) / 1000);

        return progress.getOnlineSeconds() + live;
    }

    public BattlePassSeason getActiveSeason() {
        return BattlePassStore.activeSeason(Emulator.getIntUnixTimestamp());
    }

    private BattlePassProgress getProgress(int userId, int seasonId) {
        int loginDays = 0;
        int onlineSeconds = 0;
        Set<Integer> claimed = new HashSet<>();
        Map<Integer, Integer> tasks = new HashMap<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT `login_days`, `online_seconds` FROM `olympus_battlepass_progress` WHERE `user_id` = ? AND `season_id` = ?")) {
                statement.setInt(1, userId);
                statement.setInt(2, seasonId);

                try (ResultSet set = statement.executeQuery()) {
                    if (set.next()) {
                        loginDays = set.getInt("login_days");
                        onlineSeconds = set.getInt("online_seconds");
                    }
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT c.`tier_id` FROM `olympus_battlepass_claims` c JOIN `olympus_battlepass_tiers` t ON t.`id` = c.`tier_id` WHERE c.`user_id` = ? AND t.`season_id` = ?")) {
                statement.setInt(1, userId);
                statement.setInt(2, seasonId);

                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) {
                        claimed.add(set.getInt("tier_id"));
                    }
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT p.`task_id`, p.`progress` FROM `olympus_battlepass_task_progress` p JOIN `olympus_battlepass_tasks` t ON t.`id` = p.`task_id` WHERE p.`user_id` = ? AND t.`season_id` = ?")) {
                statement.setInt(1, userId);
                statement.setInt(2, seasonId);

                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) {
                        tasks.put(set.getInt("task_id"), set.getInt("progress"));
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the Battle Pass progress of user {}", userId, e);
        }

        return new BattlePassProgress(loginDays, onlineSeconds, claimed, tasks);
    }
}
