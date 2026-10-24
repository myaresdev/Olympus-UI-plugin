package com.myares.olympus.custombadges;

import com.eu.habbo.messages.incoming.MessageHandler;

public class CustomBadgeTextsRequestEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        this.client.sendResponse(new CustomBadgeTextsComposer(CustomBadges.listAll()));
    }
}
