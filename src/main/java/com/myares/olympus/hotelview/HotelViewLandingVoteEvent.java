package com.myares.olympus.hotelview;

import com.eu.habbo.messages.incoming.MessageHandler;

public class HotelViewLandingVoteEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        HotelViewLanding.vote(this.packet.readInt(), this.packet.readInt(), this.client.getHabbo());
    }
}
