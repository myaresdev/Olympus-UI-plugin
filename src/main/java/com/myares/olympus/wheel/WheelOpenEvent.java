package com.myares.olympus.wheel;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class WheelOpenEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        this.client.sendResponse(WheelDataComposer.forUser(habbo.getHabboInfo().getId()));
        this.client.sendResponse(new WheelRecentWinsComposer(WheelManager.get().getRecentWins()));
    }
}
