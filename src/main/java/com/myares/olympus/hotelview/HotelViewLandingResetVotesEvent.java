package com.myares.olympus.hotelview;

import com.eu.habbo.messages.incoming.MessageHandler;

public class HotelViewLandingResetVotesEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (!HotelViewLanding.canEdit(this.client.getHabbo())) return;

        HotelViewLanding.resetVotes(this.packet.readInt());
    }
}
