package com.myares.olympus.hotelview;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.myares.olympus.custombadges.CustomBadgeException;

/** file name, total length, offset of this chunk, then the chunk as int length + bytes. */
public class UploadReceptionImageEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (!HotelViewLanding.canEdit(habbo)) return;

        String name = this.packet.readString();
        int total = this.packet.readInt();
        int offset = this.packet.readInt();
        int length = this.packet.readInt();

        try {
            if (length <= 0 || length > this.packet.bytesAvailable()) {
                throw new CustomBadgeException("invalid_image", "The image is empty or arrived incomplete.");
            }

            byte[] chunk = new byte[length];
            this.packet.getBuffer().readBytes(chunk);

            int received = ReceptionImages.receive(habbo.getHabboInfo().getId(), name, total, offset, chunk);
            this.client.sendResponse(ReceptionImageResultComposer.received(name, received, received == total));
        } catch (CustomBadgeException e) {
            this.client.sendResponse(ReceptionImageResultComposer.failed(name, e));
        }
    }
}
