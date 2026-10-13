package com.myares.olympus.nickicons;

import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestNickIconsEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        NickIcons.send(this.client.getHabbo());
    }
}
