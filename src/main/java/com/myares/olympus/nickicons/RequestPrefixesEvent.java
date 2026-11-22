package com.myares.olympus.nickicons;

import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestPrefixesEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        Prefixes.sendOwned(this.client.getHabbo());
    }
}
