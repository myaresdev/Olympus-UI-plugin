package com.myares.olympus.marketplace;

import com.eu.habbo.habbohotel.catalog.marketplace.MarketPlaceState;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

import java.util.List;

/** Header 1228, no payload: take back every open offer and report which ones left. */
public class CancelAllOffersEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        List<Integer> removed = MarketplaceBatch.takeBackAll(habbo, MarketPlaceState.OPEN);
        this.client.sendResponse(new MarketplaceCancelAllResultComposer(removed, true));
    }
}
