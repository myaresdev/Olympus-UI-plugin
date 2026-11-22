/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.gamecenter;

import com.eu.habbo.Emulator;
import com.myares.olympus.snowwar.SnowWarConstants;
import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.gamecenter.GameCenterAchievementsConfigurationComposer;
import com.eu.habbo.messages.outgoing.gamecenter.basejump.BaseJumpJoinQueueComposer;
import com.eu.habbo.messages.outgoing.gamecenter.basejump.BaseJumpLoadGameComposer;
import com.eu.habbo.messages.outgoing.gamecenter.basejump.BaseJumpLoadGameURLComposer;
import com.myares.olympus.snowwar.outgoing.SnowStormGenericErrorComposer;

public class GameCenterJoinGameEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int gameId = this.packet.readInt();

        if (gameId == 0) // SnowStorm
        {
            if (Emulator.getConfig().getBoolean("gamecenter.snowwar.enabled", true)) {
                SnowWarManager.getInstance().joinQueue(this.client.getHabbo());
            } else {
                this.client.sendResponse(new SnowStormGenericErrorComposer(SnowWarConstants.ERROR_INTERNAL));
            }
        } else if (gameId == 3) // BaseJump
        {
            this.client.sendResponse(new GameCenterAchievementsConfigurationComposer());
            this.client.sendResponse(new BaseJumpLoadGameURLComposer());
            this.client.sendResponse(new BaseJumpLoadGameComposer(this.client, 3));
        } else if (gameId == 4) {
            this.client.sendResponse(new BaseJumpJoinQueueComposer(4));
            this.client.sendResponse(new BaseJumpLoadGameURLComposer());
        } else {
            // AIR Game2GameNotFound (444): nothing is hosted under this game
            // type, so the hub stops waiting instead of hanging on "joining".
            this.client.sendResponse(new Game2GameNotFoundComposer());
        }
    }
}
