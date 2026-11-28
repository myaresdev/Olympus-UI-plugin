package com.myares.olympus.hotelview;

import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestReceptionImagesEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        if (!HotelViewLanding.canEdit(this.client.getHabbo())) return;

        String folder = ReceptionImages.folder();

        this.client.sendResponse(new ReceptionImagesComposer(ReceptionImages.isReadable(folder), ReceptionImages.isWritable(folder), ReceptionImages.list(folder)));
    }
}
