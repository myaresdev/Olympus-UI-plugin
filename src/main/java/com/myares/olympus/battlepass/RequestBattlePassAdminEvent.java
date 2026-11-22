package com.myares.olympus.battlepass;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestBattlePassAdminEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null || !habbo.hasPermission(BattlePassManager.PERMISSION_MANAGE)) return;

        BattlePassManager.get().sendAdmin(habbo, BattlePassAdminComposer.LOADED);
    }
}
