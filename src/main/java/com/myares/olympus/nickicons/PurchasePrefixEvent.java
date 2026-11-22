package com.myares.olympus.nickicons;

import com.eu.habbo.messages.incoming.MessageHandler;

public class PurchasePrefixEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        String text = this.packet.readString();
        String color = this.packet.readString();
        String icon = this.packet.readString();
        String effect = this.packet.readString();
        String font = this.packet.readString();

        Prefixes.purchaseCustom(this.client.getHabbo(), text, color, icon, effect, font);
    }
}
