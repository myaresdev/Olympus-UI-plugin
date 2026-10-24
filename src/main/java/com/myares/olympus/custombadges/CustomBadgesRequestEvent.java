package com.myares.olympus.custombadges;

import com.eu.habbo.messages.incoming.MessageHandler;

public class CustomBadgesRequestEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        this.client.sendResponse(new CustomBadgesComposer(CustomBadges.listForUser(this.client.getHabbo().getHabboInfo().getId())));
    }
}
