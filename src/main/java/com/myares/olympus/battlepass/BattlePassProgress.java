package com.myares.olympus.battlepass;

import java.util.Set;

public class BattlePassProgress {
    private final int loginDays;
    private final int onlineSeconds;
    private final Set<Integer> claimedTierIds;

    public BattlePassProgress(int loginDays, int onlineSeconds, Set<Integer> claimedTierIds) {
        this.loginDays = loginDays;
        this.onlineSeconds = onlineSeconds;
        this.claimedTierIds = claimedTierIds;
    }

    public int getLoginDays() {
        return loginDays;
    }

    public int getOnlineSeconds() {
        return onlineSeconds;
    }

    public boolean hasClaimed(int tierId) {
        return claimedTierIds.contains(tierId);
    }
}
