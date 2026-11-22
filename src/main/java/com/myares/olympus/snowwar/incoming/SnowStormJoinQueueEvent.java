/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.incoming;

import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.messages.incoming.MessageHandler;

public class SnowStormJoinQueueEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) {
            return;
        }

        if (!SnowWarManager.getInstance()
                .allowPacket(this.client.getHabbo().getHabboInfo().getId())) {
            return;
        }

        SnowWarManager.getInstance().joinQueue(this.client.getHabbo());
    }
}
