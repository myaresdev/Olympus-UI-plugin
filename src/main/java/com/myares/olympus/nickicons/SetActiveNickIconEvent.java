package com.myares.olympus.nickicons;

import com.eu.habbo.messages.incoming.MessageHandler;

public class SetActiveNickIconEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        NickIcons.setActive(this.client.getHabbo(), this.packet.readInt());
    }
}
