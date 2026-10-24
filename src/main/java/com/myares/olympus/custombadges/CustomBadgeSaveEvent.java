package com.myares.olympus.custombadges;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.myares.olympus.custombadges.CustomBadges.CustomBadge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** badgeId ("" creates), name, description, then the PNG as int length + bytes like the camera handlers. */
public class CustomBadgeSaveEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(CustomBadgeSaveEvent.class);

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        String badgeId = this.packet.readString();
        String name = this.packet.readString();
        String description = this.packet.readString();
        int length = this.packet.readInt();

        if (length <= 0 || length > CustomBadgeFile.MAX_BYTES || length > this.packet.bytesAvailable()) {
            LOGGER.warn("Olympus UI -> custom badge by {} rejected: {} bytes announced, {} available", habbo.getHabboInfo().getUsername(), length, this.packet.bytesAvailable());
            this.client.sendResponse(CustomBadgeResultComposer.failed(CustomBadges.ACTION_SAVE, new CustomBadgeException("too_large", "Badge image exceeds " + CustomBadgeFile.MAX_BYTES + " bytes.")));
            return;
        }

        byte[] png = new byte[length];
        this.packet.getBuffer().readBytes(png);

        try {
            CustomBadge saved = badgeId.isEmpty()
                    ? CustomBadges.create(habbo, name, description, png)
                    : CustomBadges.update(habbo, badgeId, name, description, png);
            this.client.sendResponse(CustomBadgeResultComposer.saved(saved));
        } catch (CustomBadgeException e) {
            this.client.sendResponse(CustomBadgeResultComposer.failed(CustomBadges.ACTION_SAVE, e));
        }
    }
}
