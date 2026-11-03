package com.myares.olympus.gram;

import com.eu.habbo.messages.incoming.MessageHandler;

public class GetGramPhotosEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        this.client.sendResponse(new GramPhotosComposer(Gram.photos(this.client.getHabbo())));
    }
}
