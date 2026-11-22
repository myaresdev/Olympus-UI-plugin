package com.myares.olympus.battlepass;

import java.util.Collections;
import java.util.List;

public class BattlePassSeason {
    private final int id;
    private final String name;
    private final String description;
    private final int startsAt;
    private final int endsAt;
    private final List<BattlePassTier> tiers;
    private final List<BattlePassTask> tasks;

    public BattlePassSeason(int id, String name, String description, int startsAt, int endsAt, List<BattlePassTier> tiers, List<BattlePassTask> tasks) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.tiers = Collections.unmodifiableList(tiers);
        this.tasks = Collections.unmodifiableList(tasks);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getStartsAt() {
        return startsAt;
    }

    public int getEndsAt() {
        return endsAt;
    }

    public List<BattlePassTier> getTiers() {
        return tiers;
    }

    public List<BattlePassTask> getTasks() {
        return tasks;
    }

    public BattlePassTier getTier(int level, boolean premium) {
        for (BattlePassTier tier : tiers) {
            if (tier.getLevel() == level && tier.isPremium() == premium) return tier;
        }

        return null;
    }
}
