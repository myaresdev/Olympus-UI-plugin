/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.gamecenter;

import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * The hub asks for the state of the game directory every time it opens: the leave block still
 * running (seconds) and the games left. The games a single player has finished are not counted.
 */
public class GameCenterCheckDirectoryStatusEvent extends MessageHandler {
    static final int GAMES_PLAYED_NOT_TRACKED = 0;

    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int userId = this.client.getHabbo().getHabboInfo().getId();
        SnowWarManager manager = SnowWarManager.getInstance();
        this.client.sendResponse(new GameCenterDirectoryStatusComposer(
                manager.isEnabled()
                        ? GameCenterDirectoryStatusComposer.STATUS_OK
                        : GameCenterDirectoryStatusComposer.STATUS_UNAVAILABLE,
                manager.getBlockSecondsLeft(userId),
                GAMES_PLAYED_NOT_TRACKED,
                manager.getGamesLeft(userId)));
    }
}
