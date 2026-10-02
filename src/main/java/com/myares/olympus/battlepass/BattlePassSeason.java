package com.myares.olympus.battlepass;

import java.util.Collections;
import java.util.List;

public class BattlePassSeason {
    private final int id;
    private final String name;
    private final int startsAt;
    private final int endsAt;
    private final List<BattlePassTier> tiers;

    public BattlePassSeason(int id, String name, int startsAt, int endsAt, List<BattlePassTier> tiers) {
        this.id = id;
        this.name = name;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.tiers = Collections.unmodifiableList(tiers);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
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

    public BattlePassTier getTier(int level) {
        for (BattlePassTier tier : tiers) {
            if (tier.getLevel() == level) return tier;
        }

        return null;
    }
}
