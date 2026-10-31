package com.myares.olympus.credits;

import com.eu.habbo.messages.incoming.MessageHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CreditsResponseEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(CreditsResponseEvent.class);

    @Override
    public void handle() throws Exception {
        String answer = this.packet.readString();

        if (Credits.verify(this.client.getHabbo(), answer)) return;

        LOGGER.warn("Olympus UI -> {} failed the credits challenge, disconnecting.", this.client.getHabbo() != null ? this.client.getHabbo().getHabboInfo().getUsername() : "?");
        this.client.getChannel().close();
    }
}
