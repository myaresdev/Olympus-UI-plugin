package com.myares.olympus.gram;

import com.eu.habbo.messages.incoming.MessageHandler;

public class GetGramFeedEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int page = this.packet.readInt();
        int userId = this.packet.readInt();

        this.client.sendResponse(new GramFeedComposer(Gram.feed(this.client.getHabbo().getHabboInfo().getId(), page, userId)));
    }
}
