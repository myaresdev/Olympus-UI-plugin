package com.myares.olympus.discord;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class DiscordLinkStatusComposer extends MessageComposer {
    private final DiscordLinks.Link link;
    private final boolean configured;
    private final String error;

    public DiscordLinkStatusComposer(DiscordLinks.Link link, boolean configured, String error) {
        this.link = link;
        this.configured = configured;
        this.error = error == null ? "" : error;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(DiscordLinks.DISCORD_LINK_STATUS);

        this.response.appendBoolean(this.configured);
        this.response.appendBoolean(this.link != null);
        this.response.appendString(this.link != null ? this.link.discordId : "");
        this.response.appendString(this.link != null ? this.link.username : "");
        this.response.appendString(this.link != null ? this.link.avatar : "");
        this.response.appendInt(this.link != null ? this.link.linkedAt : 0);
        this.response.appendString(this.error);

        return this.response;
    }
}
