package com.myares.olympus.discord;

import com.eu.habbo.messages.incoming.MessageHandler;

/* The client forwards the OAuth2 authorization code it received on the redirect page. */
public class DiscordLinkRequestEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        DiscordLinks.link(this.client.getHabbo(), this.packet.readString());
    }
}
