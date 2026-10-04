package com.myares.olympus.hotelview;

import com.eu.habbo.messages.incoming.MessageHandler;

import java.util.Collections;

public class HotelViewLandingSaveSceneEvent extends MessageHandler {
    private static final int MAX_URL_LENGTH = 512;

    @Override
    public void handle() throws Exception {
        if (!HotelViewLanding.canEdit(this.client.getHabbo())) return;

        HotelViewLanding.saveScene(new HotelViewLanding.Scene(
                limited(this.packet.readString()),
                limited(this.packet.readString()),
                limited(this.packet.readString()),
                limited(this.packet.readString()),
                this.packet.readInt(), this.packet.readInt(),
                this.packet.readInt(), this.packet.readInt(),
                this.packet.readInt(), this.packet.readInt(),
                this.packet.readInt(), this.packet.readInt(),
                this.packet.readBoolean(),
                this.packet.readString(),
                this.packet.readInt(),
                Collections.<HotelViewLanding.HallOfFameUser>emptyList()));
    }

    static String limited(String value) {
        return HotelViewLandingSaveEvent.limited(value, MAX_URL_LENGTH);
    }
}
