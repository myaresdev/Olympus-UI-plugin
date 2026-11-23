package com.myares.olympus.battlepass;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class BattlePassComposer extends MessageComposer {
    private final BattlePassSeason season;
    private final BattlePassProgress progress;
    private final int xp;
    private final int onlineSeconds;
    private final int xpPerLogin;
    private final int xpPerHour;
    private final boolean premium;

    public BattlePassComposer(BattlePassSeason season, BattlePassProgress progress, int xp, int onlineSeconds, int xpPerLogin, int xpPerHour, boolean premium) {
        this.season = season;
        this.progress = progress;
        this.xp = xp;
        this.onlineSeconds = onlineSeconds;
        this.xpPerLogin = xpPerLogin;
        this.xpPerHour = xpPerHour;
        this.premium = premium;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(BattlePassManager.BATTLE_PASS);
        write(this.response, this.season, this.progress, this.xp, this.onlineSeconds, this.xpPerLogin, this.xpPerHour, this.premium);

        return this.response;
    }

    /* Mirrored by BattlePassParser in olympus-renderer: any change here changes both. */
    static void write(ServerMessage message, BattlePassSeason season, BattlePassProgress progress, int xp, int onlineSeconds, int xpPerLogin, int xpPerHour, boolean premium) {
        message.appendBoolean(season != null);

        if (season == null) return;

        message.appendInt(season.getId());
        message.appendString(season.getName());
        message.appendString(season.getDescription());
        message.appendInt(season.getEndsAt());
        message.appendInt(xp);
        message.appendInt(progress.getLoginDays());
        message.appendInt(onlineSeconds / 60);
        message.appendInt(xpPerLogin);
        message.appendInt(xpPerHour);
        message.appendBoolean(premium);
        message.appendInt(season.getTiers().size());

        for (BattlePassTier tier : season.getTiers()) {
            boolean claimed = progress.hasClaimed(tier.getId());

            message.appendInt(tier.getLevel());
            message.appendBoolean(tier.isPremium());
            message.appendInt(tier.getXpRequired());
            message.appendString(tier.getRewardType());
            message.appendInt(tier.getAmount());
            message.appendInt(tier.getPointsType());
            message.appendString(tier.getData());
            message.appendBoolean(!claimed && xp >= tier.getXpRequired() && (premium || !tier.isPremium()));
            message.appendBoolean(claimed);
        }

        message.appendInt(season.getTasks().size());

        for (BattlePassTask task : season.getTasks()) {
            message.appendInt(task.getId());
            message.appendString(task.getType());
            message.appendString(task.getTitle());
            message.appendString(task.getDescription());
            message.appendInt(Math.min(progress.getTaskProgress(task, onlineSeconds), task.maxGoal()));
            message.appendInt(task.getLevels().size());

            for (BattlePassTask.Level level : task.getLevels()) {
                message.appendInt(level.goal);
                message.appendInt(level.points);
            }
        }
    }
}
