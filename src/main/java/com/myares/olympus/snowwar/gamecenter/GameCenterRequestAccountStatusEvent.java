/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.gamecenter;

import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.gamecenter.GameCenterAccountInfoComposer;

public class GameCenterRequestAccountStatusEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int gameId = this.packet.readInt();

        if (this.client.getHabbo() == null) {
            return;
        }

        // AIR games_main footer: the free games left, plus the extra games the
        // player bought with tokens; -1 means unlimited and hides the counter.
        this.client.sendResponse(new GameCenterAccountInfoComposer(
                gameId,
                SnowWarManager.getInstance()
                        .getGamesLeft(this.client.getHabbo().getHabboInfo().getId())));
    }
}
