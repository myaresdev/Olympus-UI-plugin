package com.myares.olympus.wheel;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class WheelSpinEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1500;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        WheelManager wheel = WheelManager.get();
        WheelPrize prize = wheel.spin(habbo);

        if (prize != null) this.client.sendResponse(new WheelResultComposer(prize.id));

        // Always resend the balance so the client unlocks the wheel, even on a refused spin.
        this.client.sendResponse(WheelDataComposer.forUser(habbo.getHabboInfo().getId()));

        if (prize != null) this.client.sendResponse(new WheelRecentWinsComposer(wheel.getRecentWins()));
    }
}
