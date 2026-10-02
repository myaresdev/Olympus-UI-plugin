package com.myares.olympus.battlepass;

import com.eu.habbo.messages.incoming.MessageHandler;

public class ClaimBattlePassTierEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int level = this.packet.readInt();
        BattlePassManager manager = BattlePassManager.get();

        manager.claim(this.client.getHabbo(), level);
        manager.sendState(this.client.getHabbo());
    }
}
