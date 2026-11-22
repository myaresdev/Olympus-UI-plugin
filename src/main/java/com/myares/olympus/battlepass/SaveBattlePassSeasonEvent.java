package com.myares.olympus.battlepass;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** id 0 creates a season, a known id renames or reschedules it. */
public class SaveBattlePassSeasonEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null || !habbo.hasPermission(BattlePassManager.PERMISSION_MANAGE)) return;

        int id = this.packet.readInt();
        String name = this.packet.readString();
        String description = this.packet.readString();
        int startsAt = this.packet.readInt();
        int endsAt = this.packet.readInt();

        BattlePassEdits.Season edit = BattlePassEdits.season(id, name, description, startsAt, endsAt);

        BattlePassManager.get().finishEdit(habbo, edit != null && BattlePassStore.saveSeason(edit) > 0);
    }
}
