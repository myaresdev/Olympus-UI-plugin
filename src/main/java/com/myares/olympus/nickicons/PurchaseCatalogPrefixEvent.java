package com.myares.olympus.nickicons;

import com.eu.habbo.messages.incoming.MessageHandler;

public class PurchaseCatalogPrefixEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        Prefixes.purchaseCatalog(this.client.getHabbo(), this.packet.readInt());
    }
}
