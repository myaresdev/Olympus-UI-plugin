package com.myares.olympus.nickicons;

import com.eu.habbo.messages.incoming.MessageHandler;

public class SetActivePrefixEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        Prefixes.setActive(this.client.getHabbo(), this.packet.readInt());
    }
}
