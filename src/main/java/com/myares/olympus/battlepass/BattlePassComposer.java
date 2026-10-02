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

    public BattlePassComposer(BattlePassSeason season, BattlePassProgress progress, int xp, int onlineSeconds, int xpPerLogin, int xpPerHour) {
        this.season = season;
        this.progress = progress;
        this.xp = xp;
        this.onlineSeconds = onlineSeconds;
        this.xpPerLogin = xpPerLogin;
        this.xpPerHour = xpPerHour;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(BattlePassManager.BATTLE_PASS);
        this.response.appendBoolean(this.season != null);

        if (this.season == null) {
            return this.response;
        }

        this.response.appendInt(this.season.getId());
        this.response.appendString(this.season.getName());
        this.response.appendInt(this.season.getEndsAt());
        this.response.appendInt(this.xp);
        this.response.appendInt(this.progress.getLoginDays());
        this.response.appendInt(this.onlineSeconds / 60);
        this.response.appendInt(this.xpPerLogin);
        this.response.appendInt(this.xpPerHour);
        this.response.appendInt(this.season.getTiers().size());

        for (BattlePassTier tier : this.season.getTiers()) {
            boolean claimed = this.progress.hasClaimed(tier.getId());

            this.response.appendInt(tier.getLevel());
            this.response.appendInt(tier.getXpRequired());
            this.response.appendString(tier.getRewardType());
            this.response.appendInt(tier.getAmount());
            this.response.appendInt(tier.getPointsType());
            this.response.appendString(tier.getData());
            this.response.appendBoolean(!claimed && this.xp >= tier.getXpRequired());
            this.response.appendBoolean(claimed);
        }

        return this.response;
    }
}
