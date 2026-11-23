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

    /*
     * Login days and time online are kept per season already: tasks of those types read them,
     * so they count from the season's first day and need the session still running added in.
     */
    public int getTaskProgress(BattlePassTask task, int onlineSeconds) {
        switch (task.getType()) {
            case BattlePassTask.LOGIN_DAYS:
                return loginDays;
            case BattlePassTask.ONLINE_TIME:
                return onlineSeconds / 60;
            default:
                Integer value = taskProgress.get(task.getId());

                return value == null ? 0 : value;
        }
    }

    public int getTaskXp(BattlePassSeason season, int onlineSeconds) {
        int xp = 0;

        for (BattlePassTask task : season.getTasks()) {
            xp += task.pointsFor(getTaskProgress(task, onlineSeconds));
        }

        return xp;
    }
}
