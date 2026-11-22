/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.gamecenter;

import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.messages.incoming.MessageHandler;

/** AIR GetSnowWarGameTokensOfferComposer (980): asks for the token offers. */
public class GetSnowWarGameTokensOfferEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) {
            return;
        }
        this.client.sendResponse(new SnowWarGameTokensComposer(
                SnowWarManager.getInstance().getTokenOffers().loadOffers()));
    }
}
