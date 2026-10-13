package com.myares.olympus.infostand;

import com.eu.habbo.messages.incoming.MessageHandler;

/* Olympus-UI's RoomUnitBackgroundComposer: background, stand, overlay, card background, border. */
public class SaveInfostandDecorationEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int background = this.packet.readInt();
        int stand = this.packet.readInt();
        int overlay = this.packet.readInt();
        int cardBackground = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : 0;
        int border = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : 0;

        InfostandDecoration.save(this.client.getHabbo(), new InfostandDecoration.Decoration(background, stand, overlay, cardBackground, border));
    }
}
