package com.myares.olympus.nickicons;

import com.eu.habbo.messages.incoming.MessageHandler;

public class DeletePrefixEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        Prefixes.delete(this.client.getHabbo(), this.packet.readInt());
    }
}
