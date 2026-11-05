package com.myares.olympus.gram;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Posts one of the owned camera photos; the reply is the fresh first page of the home feed. */
public class GramPublishPhotoEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        Gram.publishPhoto(habbo, this.packet.readInt());
        this.client.sendResponse(new GramFeedComposer(Gram.feed(habbo.getHabboInfo().getId(), 0, Gram.FRIENDS_FEED)));
    }
}
