package com.myares.olympus.friends;

import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestFriendRoomsEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        this.client.sendResponse(new FriendRoomsComposer(this.client.getHabbo()));
    }
}
