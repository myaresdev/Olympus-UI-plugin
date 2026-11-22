/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.incoming;

import com.myares.olympus.snowwar.SnowWarGame;
import com.myares.olympus.snowwar.SnowWarGamePlayer;
import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.messages.incoming.MessageHandler;

public class SnowStormPlayAgainEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) {
            return;
        }

        int userId = this.client.getHabbo().getHabboInfo().getId();
        SnowWarGame game = SnowWarManager.getInstance().getGameByUserId(userId);

        // After the restart window the ended game is cleaned up and the user no
        // longer maps to it; treat "play again" as a plain fresh queue join so
        // the button never goes dead on the results screen.
        if (game == null) {
            SnowWarManager.getInstance().joinQueue(this.client.getHabbo());
            return;
        }

        SnowWarGamePlayer player = game.getPlayer(userId);
        if (player == null) {
            SnowWarManager.getInstance().joinQueue(this.client.getHabbo());
            return;
        }

        game.handlePlayAgain(player);
    }
}
