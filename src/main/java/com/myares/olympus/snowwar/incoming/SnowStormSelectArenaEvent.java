/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.incoming;

import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.messages.incoming.MessageHandler;

public class SnowStormSelectArenaEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) {
            return;
        }

        SnowWarManager manager = SnowWarManager.getInstance();
        int userId = this.client.getHabbo().getHabboInfo().getId();
        if (!manager.allowPacket(userId)) {
            return;
        }

        if (!SnowWarPacket.hasInts(this.packet.bytesAvailable(), 1)) {
            SnowWarPacket.reject(userId, "select arena", "unexpected payload length");
            return;
        }
        manager.selectArena(this.client.getHabbo(), this.packet.readInt());
    }
}
