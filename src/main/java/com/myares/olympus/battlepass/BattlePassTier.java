package com.myares.olympus.battlepass;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class BattlePassTier {
    public static final String REWARD_CREDITS = "credits";
    public static final String REWARD_PIXELS = "pixels";
    public static final String REWARD_POINTS = "points";
    public static final String REWARD_BADGE = "badge";
    public static final String REWARD_FURNI = "furni";
    public static final Set<String> REWARD_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            REWARD_CREDITS, REWARD_PIXELS, REWARD_POINTS, REWARD_BADGE, REWARD_FURNI)));

    private final int id;
    private final int level;
    private final boolean premium;
    private final int xpRequired;
    private final String rewardType;
    private final int amount;
    private final int pointsType;
    private final String data;

    public BattlePassTier(int id, int level, boolean premium, int xpRequired, String rewardType, int amount, int pointsType, String data) {
        this.id = id;
        this.level = level;
        this.premium = premium;
        this.xpRequired = xpRequired;
        this.rewardType = rewardType;
        this.amount = amount;
        this.pointsType = pointsType;
        this.data = data;
    }

    public int getId() {
        return id;
    }

    /** Whether the reward can be handed out; a furni reward needs its base item to exist. */
    public boolean isDeliverable(boolean furniExists) {
        return REWARD_TYPES.contains(rewardType) && (!REWARD_FURNI.equals(rewardType) || furniExists);
    }

    public int getLevel() {
        return level;
    }

    public boolean isPremium() {
        return premium;
    }

    public int getXpRequired() {
        return xpRequired;
    }

    public String getRewardType() {
        return rewardType;
    }

    public int getAmount() {
        return amount;
    }

    public int getPointsType() {
        return pointsType;
    }

    public String getData() {
        return data;
    }
}
