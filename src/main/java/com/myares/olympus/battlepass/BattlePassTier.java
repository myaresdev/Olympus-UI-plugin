package com.myares.olympus.battlepass;

public class BattlePassTier {
    public static final String REWARD_CREDITS = "credits";
    public static final String REWARD_PIXELS = "pixels";
    public static final String REWARD_POINTS = "points";
    public static final String REWARD_BADGE = "badge";
    public static final String REWARD_FURNI = "furni";

    private final int id;
    private final int level;
    private final int xpRequired;
    private final String rewardType;
    private final int amount;
    private final int pointsType;
    private final String data;

    public BattlePassTier(int id, int level, int xpRequired, String rewardType, int amount, int pointsType, String data) {
        this.id = id;
        this.level = level;
        this.xpRequired = xpRequired;
        this.rewardType = rewardType;
        this.amount = amount;
        this.pointsType = pointsType;
        this.data = data;
    }

    public int getId() {
        return id;
    }

    public int getLevel() {
        return level;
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
