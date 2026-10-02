package com.myares.olympus.battlepass;

import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestBattlePassEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        BattlePassManager.get().sendState(this.client.getHabbo());
    }
}
