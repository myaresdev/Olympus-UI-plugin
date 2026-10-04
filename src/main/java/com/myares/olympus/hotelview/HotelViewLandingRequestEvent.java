package com.myares.olympus.hotelview;

import com.eu.habbo.messages.incoming.MessageHandler;

public class HotelViewLandingRequestEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        HotelViewLanding.send(this.client.getHabbo());
    }
}
