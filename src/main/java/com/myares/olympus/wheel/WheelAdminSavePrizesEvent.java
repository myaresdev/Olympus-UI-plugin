package com.myares.olympus.wheel;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

import java.util.HashSet;
import java.util.Set;

/**
 * The editor sends the full prize list in display order: id <= 0 inserts, a known id
 * updates, and any enabled prize missing from the list gets soft-disabled.
 */
public class WheelAdminSavePrizesEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null || !habbo.hasPermission(WheelManager.PERMISSION_ADMIN)) return;

        int count = this.packet.readInt();
        if (count <= 0 || count > WheelManager.MAX_PRIZES_PER_SAVE) return;

        WheelManager wheel = WheelManager.get();
        Set<Integer> keptIds = new HashSet<>();

        for (int i = 0; i < count; i++) {
            int id = this.packet.readInt();
            String type = this.packet.readString();
            String value = this.packet.readString();
            int amount = this.packet.readInt();
            int pointsType = this.packet.readInt();
            int weight = this.packet.readInt();
            String label = this.packet.readString();

            int savedId = wheel.savePrize(id, type, value, amount, pointsType, weight, label, i);
            if (savedId > 0) keptIds.add(savedId);
        }

        wheel.disablePrizesNotIn(keptIds);
        wheel.reload();

        this.client.sendResponse(new WheelAdminPrizesComposer(wheel.getPrizes()));
        this.client.sendResponse(WheelDataComposer.forUser(habbo.getHabboInfo().getId()));
    }
}
