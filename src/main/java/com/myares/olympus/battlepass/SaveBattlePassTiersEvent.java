package com.myares.olympus.battlepass;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

import java.util.ArrayList;
import java.util.List;

/** The editor sends the season's full reward list: id 0 inserts, a known id updates, a missing one is removed. */
public class SaveBattlePassTiersEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null || !habbo.hasPermission(BattlePassManager.PERMISSION_MANAGE)) return;

        int seasonId = this.packet.readInt();
        int count = this.packet.readInt();
        if (count < 0 || count > BattlePassEdits.MAX_TIERS) return;

        List<BattlePassEdits.Tier> edits = new ArrayList<>();
        boolean valid = true;

        for (int i = 0; i < count; i++) {
            int id = this.packet.readInt();
            int level = this.packet.readInt();
            boolean premium = this.packet.readInt() == 1;
            int xpRequired = this.packet.readInt();
            String rewardType = this.packet.readString();
            int amount = this.packet.readInt();
            int pointsType = this.packet.readInt();
            String data = this.packet.readString();

            BattlePassEdits.Tier edit = BattlePassEdits.tier(id, level, premium, xpRequired, rewardType, amount, pointsType, data);

            if (edit == null) valid = false;
            else edits.add(edit);
        }

        BattlePassManager.get().finishEdit(habbo, valid && BattlePassEdits.distinctSlots(edits) && BattlePassStore.saveTiers(seasonId, edits));
    }
}
