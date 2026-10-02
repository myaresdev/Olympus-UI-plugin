package com.myares.olympus.hotlooks;

import com.eu.habbo.messages.incoming.MessageHandler;

public class GetHotLooksEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int count = this.packet.readInt();
        String gender = this.client.getHabbo().getHabboInfo().getGender().name();

        this.client.sendResponse(new HotLooksComposer(HotLooks.forGender(gender, count)));
    }
}
