/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.incoming;

import com.myares.olympus.snowwar.SnowWarGame;
import com.myares.olympus.snowwar.SnowWarGamePlayer;
import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.messages.incoming.MessageHandler;

public class SnowStormThrowAtPlayerEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) {
            return;
        }

        int userId = this.client.getHabbo().getHabboInfo().getId();
        if (!SnowWarManager.getInstance().allowPacket(userId)) {
            return;
        }

        // targetObjectId, trajectory [, turn, subturn]
        if (!SnowWarPacket.hasInts(this.packet.bytesAvailable(), 2)) {
            SnowWarPacket.reject(userId, "throw at player", "unexpected payload length");
            return;
        }
        int targetObjectId = this.packet.readInt();
        int trajectory = this.packet.readInt();
        if (targetObjectId <= 0 || !SnowWarPacket.isTrajectory(trajectory)) {
            SnowWarPacket.reject(
                    userId, "throw at player", "bad target " + targetObjectId + " or trajectory " + trajectory);
            return;
        }
        SnowWarGame game = SnowWarManager.getInstance().getGameByUserId(userId);

        if (game == null) {
            return;
        }

        SnowWarGamePlayer player = game.getPlayer(userId);
        if (player == null) {
            return;
        }

        game.handleThrowAtPlayer(player, targetObjectId, trajectory);
    }
}
