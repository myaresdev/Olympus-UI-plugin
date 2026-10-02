package com.myares.olympus.discord;

import com.eu.habbo.messages.incoming.MessageHandler;

public class DiscordUnlinkEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        DiscordLinks.unlink(this.client.getHabbo());
    }
}
