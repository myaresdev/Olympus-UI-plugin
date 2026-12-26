package com.myares.olympus.inventory;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.Item;
import com.eu.habbo.habbohotel.users.HabboManager;
import com.eu.habbo.messages.rcon.RCONMessage;
import com.google.gson.Gson;

public class GiveFurni extends RCONMessage<GiveFurni.Request> {
    public GiveFurni() {
        super(Request.class);
    }

    @Override
    public void handle(Gson gson, Request json) {
        Item baseItem = Emulator.getGameEnvironment().getItemManager().getItem(json.itemid);

        if (baseItem == null || !FurniDelivery.validAmount(json.amount)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = baseItem == null ? "unknown furni " + json.itemid : "amount must be 1 to " + FurniDelivery.MAX_AMOUNT;
            return;
        }

        if (Emulator.getGameServer().getGameClientManager().getHabbo(json.user_id) == null
                && HabboManager.getOfflineHabboInfo(json.user_id) == null) {
            this.status = RCONMessage.HABBO_NOT_FOUND;
            this.message = "unknown user " + json.user_id;
            return;
        }

        if (!FurniDelivery.give(json.user_id, baseItem, json.amount)) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "the furni could not be created";
        }
    }

    static class Request {
        public int user_id = -1;
        public int itemid = -1;
        public int amount = 1;
    }
}
