package com.myares.olympus.badges;

import com.eu.habbo.Emulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Owner count and rarity of a badge (2895 in, 3228 out), shown by the badge display furni. The rarity
 * tiers follow the thresholds the official client advertises in {@code badge_leaderboard.info.rarity.*}:
 * unique = 1 owner, legendary up to 3, epic up to 10, rare up to 50, uncommon up to 200, common beyond.
 * Legendary, epic and rare read the same settings as the badge leaderboard, so the furni and the board
 * agree when a hotel changes them. A rarity picked in the badge manager wins; its mythical tier has no
 * id here and shows as legendary.
 */
public final class BadgeInfo {
    private static final Logger LOGGER = LoggerFactory.getLogger(BadgeInfo.class);

    public static final int GET_BADGE_INFO = 2895;
    public static final int BADGE_INFO = 3228;

    public static final int RARITY_COMMON = 0;
    public static final int RARITY_UNCOMMON = 1;
    public static final int RARITY_RARE = 2;
    public static final int RARITY_EPIC = 3;
    public static final int RARITY_LEGENDARY = 4;
    public static final int RARITY_UNIQUE = 5;

    /* users_badges.badge_code is a VARCHAR(32): a longer code cannot be owned by anyone. */
    static final int MAX_CODE_LENGTH = 32;
    private static final int UNCOMMON_MAX_OWNERS = 200;

    private BadgeInfo() {
    }

    public static int countOwners(String badgeCode) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(DISTINCT user_id) AS owners FROM users_badges WHERE badge_code = ?")) {
            statement.setString(1, badgeCode);
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) return set.getInt("owners");
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not count the owners of badge {}", badgeCode, e);
        }

        return 0;
    }

    public static int rarityOf(String badgeCode, int ownerCount) {
        String manual = BadgeAdmin.manualRarity(badgeCode);

        return manual != null ? rarityId(manual) : rarityOf(ownerCount);
    }

    static int rarityId(String rarity) {
        switch (rarity) {
            case "unique":
                return RARITY_UNIQUE;
            case "mythical":
            case "legendary":
                return RARITY_LEGENDARY;
            case "epic":
                return RARITY_EPIC;
            case "rare":
                return RARITY_RARE;
            default:
                return RARITY_COMMON;
        }
    }

    public static int rarityOf(int ownerCount) {
        return rarityOf(
                ownerCount,
                BadgeLeaderboard.maxOwners("legendary", 3),
                BadgeLeaderboard.maxOwners("epic", 10),
                BadgeLeaderboard.maxOwners("rare", 50));
    }

    static int rarityOf(int ownerCount, int legendaryMax, int epicMax, int rareMax) {
        if (ownerCount <= 1) return RARITY_UNIQUE;
        if (ownerCount <= legendaryMax) return RARITY_LEGENDARY;
        if (ownerCount <= epicMax) return RARITY_EPIC;
        if (ownerCount <= rareMax) return RARITY_RARE;
        if (ownerCount <= UNCOMMON_MAX_OWNERS) return RARITY_UNCOMMON;
        return RARITY_COMMON;
    }
}
