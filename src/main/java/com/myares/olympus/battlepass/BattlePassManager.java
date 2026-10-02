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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Daily logins and time spent online feed one XP counter per season; tiers unlock
 * as the counter grows and the server hands out each reward exactly once.
 * XP is derived, never stored: login_days * xp_per_login + online_hours * xp_per_hour.
 */
public class BattlePassManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(BattlePassManager.class);

    public static final int REQUEST_BATTLE_PASS = 4820;
    public static final int CLAIM_BATTLE_PASS_TIER = 4821;
    public static final int BATTLE_PASS = 4822;

    static final String CONFIG_XP_PER_LOGIN = "olympus.battlepass.xp_per_login";
    static final String CONFIG_XP_PER_HOUR = "olympus.battlepass.xp_per_hour";
    static final int DEFAULT_XP_PER_LOGIN = 100;
    static final int DEFAULT_XP_PER_HOUR = 60;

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

    private final ConcurrentHashMap<Integer, Long> sessionStarts = new ConcurrentHashMap<>();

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

    public void sendState(Habbo habbo) {
        BattlePassSeason season = getActiveSeason();

        if (season == null) {
            habbo.getClient().sendResponse(new BattlePassComposer(null, null, 0, 0, getXpPerLogin(), getXpPerHour()));
            return;
        }

        BattlePassProgress progress = getProgress(habbo.getHabboInfo().getId(), season.getId());
        int onlineSeconds = totalOnlineSeconds(habbo.getHabboInfo().getId(), progress);

        habbo.getClient().sendResponse(new BattlePassComposer(season, progress, computeXp(progress.getLoginDays(), onlineSeconds), onlineSeconds, getXpPerLogin(), getXpPerHour()));
    }

    /** Hands out the tier's reward when the user has reached it and never claimed it before. */
    public boolean claim(Habbo habbo, int level) {
        BattlePassSeason season = getActiveSeason();
        if (season == null) return false;

        BattlePassTier tier = season.getTier(level);
        if (tier == null) return false;

        int userId = habbo.getHabboInfo().getId();
        BattlePassProgress progress = getProgress(userId, season.getId());

        if (progress.hasClaimed(tier.getId())) return false;
        if (computeXp(progress.getLoginDays(), totalOnlineSeconds(userId, progress)) < tier.getXpRequired()) return false;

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

        giveReward(habbo, tier);
        return true;
    }

    private void giveReward(Habbo habbo, BattlePassTier tier) {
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
                Item base = Emulator.getGameEnvironment().getItemManager().getItem(tier.getData());

                if (base == null) {
                    LOGGER.error("Olympus UI -> Battle Pass tier {} rewards unknown furni '{}'", tier.getId(), tier.getData());
                    return;
                }

                for (int i = 0; i < Math.max(1, tier.getAmount()); i++) {
                    HabboItem item = Emulator.getGameEnvironment().getItemManager().createItem(habbo.getHabboInfo().getId(), base, 0, 0, "");
                    habbo.addFurniture(item);
                }
                break;
            default:
                LOGGER.error("Olympus UI -> Battle Pass tier {} has unknown reward type '{}'", tier.getId(), tier.getRewardType());
        }
    }

    public int computeXp(int loginDays, int onlineSeconds) {
        return loginDays * getXpPerLogin() + (int) ((long) onlineSeconds * getXpPerHour() / 3600L);
    }

    private int totalOnlineSeconds(int userId, BattlePassProgress progress) {
        Long start = sessionStarts.get(userId);
        int live = start == null ? 0 : (int) Math.max(0, (System.currentTimeMillis() - start) / 1000);

        return progress.getOnlineSeconds() + live;
    }

    public BattlePassSeason getActiveSeason() {
        int now = Emulator.getIntUnixTimestamp();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            int id;
            String name;
            int startsAt;
            int endsAt;

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT `id`, `name`, `starts_at`, `ends_at` FROM `olympus_battlepass_seasons` WHERE `starts_at` <= ? AND `ends_at` > ? ORDER BY `starts_at` DESC LIMIT 1")) {
                statement.setInt(1, now);
                statement.setInt(2, now);

                try (ResultSet set = statement.executeQuery()) {
                    if (!set.next()) return null;

                    id = set.getInt("id");
                    name = set.getString("name");
                    startsAt = set.getInt("starts_at");
                    endsAt = set.getInt("ends_at");
                }
            }

            List<BattlePassTier> tiers = new ArrayList<>();

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT `id`, `level`, `xp_required`, `reward_type`, `amount`, `points_type`, `data` FROM `olympus_battlepass_tiers` WHERE `season_id` = ? ORDER BY `level` ASC")) {
                statement.setInt(1, id);

                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) {
                        tiers.add(new BattlePassTier(set.getInt("id"), set.getInt("level"), set.getInt("xp_required"), set.getString("reward_type"), set.getInt("amount"), set.getInt("points_type"), set.getString("data")));
                    }
                }
            }

            return new BattlePassSeason(id, name, startsAt, endsAt, tiers);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the Battle Pass season", e);
            return null;
        }
    }

    private BattlePassProgress getProgress(int userId, int seasonId) {
        int loginDays = 0;
        int onlineSeconds = 0;
        Set<Integer> claimed = new HashSet<>();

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
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the Battle Pass progress of user {}", userId, e);
        }

        return new BattlePassProgress(loginDays, onlineSeconds, claimed);
    }
}
