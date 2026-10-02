package com.myares.olympus.marketplace;

import com.eu.habbo.habbohotel.catalog.marketplace.MarketPlace;
import com.eu.habbo.habbohotel.catalog.marketplace.MarketPlaceState;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Header 2058 (state): clear one tab of the own offers. Arcturus keeps no separate history, so
 * SOLD (2) redeems the waiting credits and EXPIRED (3) takes the unsold items back into the
 * inventory; both leave the tab empty, nothing is thrown away.
 */
public class ClearOwnHistoryEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        int state = this.packet.readInt();
        boolean success;

        if (state == MarketPlaceState.SOLD.getState()) {
            MarketPlace.getCredits(this.client);
            success = true;
        } else if (state == MarketPlaceState.CLOSED.getState()) {
            MarketplaceBatch.takeBackAll(habbo, MarketPlaceState.CLOSED);
            success = true;
        } else {
            success = false;
        }

        this.client.sendResponse(new MarketplaceClearOwnHistoryResultComposer(success));
    }
}
