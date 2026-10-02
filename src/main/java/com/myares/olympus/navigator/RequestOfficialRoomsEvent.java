package com.myares.olympus.navigator;

import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestOfficialRoomsEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        this.client.sendResponse(new OfficialRoomsComposer(OfficialRooms.load()));
    }
}
