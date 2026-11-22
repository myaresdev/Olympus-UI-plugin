package com.myares.olympus.battlepass;

import java.util.Map;
import java.util.Set;

public class BattlePassProgress {
    private final int loginDays;
    private final int onlineSeconds;
    private final Set<Integer> claimedTierIds;
    private final Map<Integer, Integer> taskProgress;

    public BattlePassProgress(int loginDays, int onlineSeconds, Set<Integer> claimedTierIds, Map<Integer, Integer> taskProgress) {
        this.loginDays = loginDays;
        this.onlineSeconds = onlineSeconds;
        this.claimedTierIds = claimedTierIds;
        this.taskProgress = taskProgress;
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

    public int getTaskProgress(int taskId) {
        Integer value = taskProgress.get(taskId);

        return value == null ? 0 : value;
    }

    public int getTaskXp(BattlePassSeason season) {
        int xp = 0;

        for (BattlePassTask task : season.getTasks()) {
            xp += task.pointsFor(getTaskProgress(task.getId()));
        }

        return xp;
    }
}
