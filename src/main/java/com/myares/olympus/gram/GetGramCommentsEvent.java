package com.myares.olympus.gram;

import com.eu.habbo.messages.incoming.MessageHandler;

public class GetGramCommentsEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int postId = this.packet.readInt();

        this.client.sendResponse(new GramCommentsComposer(postId, Gram.comments(this.client.getHabbo(), postId)));
    }
}
