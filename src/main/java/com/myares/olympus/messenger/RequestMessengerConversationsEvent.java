package com.myares.olympus.messenger;

import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestMessengerConversationsEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        this.client.sendResponse(new MessengerConversationsComposer(OlympusMessenger.conversations(this.client.getHabbo().getHabboInfo().getId())));
    }
}
