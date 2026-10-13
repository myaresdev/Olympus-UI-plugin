package com.myares.olympus.nickicons;

import com.eu.habbo.messages.incoming.MessageHandler;

public class SetDisplayOrderEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        NickIcons.setDisplayOrder(this.client.getHabbo(), this.packet.readString());
    }
}
