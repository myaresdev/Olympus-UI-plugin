package com.myares.olympus.wheel;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class WheelBuySpinEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        WheelManager.get().buySpin(habbo);
        this.client.sendResponse(WheelDataComposer.forUser(habbo.getHabboInfo().getId()));
    }
}
