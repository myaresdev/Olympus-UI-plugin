package com.myares.olympus.wheel;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class WheelAdminGetPrizesEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null || !habbo.hasPermission(WheelManager.PERMISSION_ADMIN)) return;

        this.client.sendResponse(new WheelAdminPrizesComposer(WheelManager.get().getPrizes()));
    }
}
