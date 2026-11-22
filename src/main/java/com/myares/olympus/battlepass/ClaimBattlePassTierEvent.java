package com.myares.olympus.battlepass;

import com.eu.habbo.messages.incoming.MessageHandler;

public class ClaimBattlePassTierEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int level = this.packet.readInt();
        /* A client older than the premium track sends the level alone. */
        boolean premium = this.packet.bytesAvailable() >= 4 && this.packet.readInt() == 1;
        BattlePassManager manager = BattlePassManager.get();

        manager.claim(this.client.getHabbo(), level, premium);
        manager.sendState(this.client.getHabbo());
    }
}
