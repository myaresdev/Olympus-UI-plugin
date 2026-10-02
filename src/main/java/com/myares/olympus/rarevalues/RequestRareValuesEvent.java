package com.myares.olympus.rarevalues;

import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestRareValuesEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 5000;
    }

    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        this.client.sendResponse(new RareValuesComposer(RareValuesCatalog.values()));
    }
}
