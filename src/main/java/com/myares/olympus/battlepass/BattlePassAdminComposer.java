package com.myares.olympus.battlepass;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/** Every season as stored, for the in-client editor, plus the outcome of the save that asked for it. */
public final class BattlePassAdminComposer extends MessageComposer {
    public static final int LOADED = 0;
    public static final int SAVED = 1;
    public static final int REJECTED = 2;

    private final int result;
    private final List<BattlePassSeason> seasons;

    public BattlePassAdminComposer(int result, List<BattlePassSeason> seasons) {
        this.result = result;
        this.seasons = seasons;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(BattlePassManager.BATTLE_PASS_ADMIN);
        write(this.response, this.result, this.seasons);

        return this.response;
    }

    /* Mirrored by BattlePassAdminParser in olympus-renderer: any change here changes both. */
    static void write(ServerMessage message, int result, List<BattlePassSeason> seasons) {
        message.appendInt(result);
        message.appendInt(seasons.size());

        for (BattlePassSeason season : seasons) {
            message.appendInt(season.getId());
            message.appendString(season.getName());
            message.appendString(season.getDescription());
            message.appendInt(season.getStartsAt());
            message.appendInt(season.getEndsAt());
            message.appendInt(season.getTiers().size());

            for (BattlePassTier tier : season.getTiers()) {
                message.appendInt(tier.getId());
                message.appendInt(tier.getLevel());
                message.appendBoolean(tier.isPremium());
                message.appendInt(tier.getXpRequired());
                message.appendString(tier.getRewardType());
                message.appendInt(tier.getAmount());
                message.appendInt(tier.getPointsType());
                message.appendString(tier.getData());
            }

            message.appendInt(season.getTasks().size());

            for (BattlePassTask task : season.getTasks()) {
                message.appendInt(task.getId());
                message.appendString(task.getType());
                message.appendString(task.getTitle());
                message.appendString(task.getDescription());
                message.appendInt(task.getLevels().size());

                for (BattlePassTask.Level level : task.getLevels()) {
                    message.appendInt(level.goal);
                    message.appendInt(level.points);
                }
            }
        }
    }
}
