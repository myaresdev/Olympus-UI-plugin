package com.myares.olympus.custombadges;

import com.eu.habbo.messages.incoming.MessageHandler;

public class CustomBadgeDeleteEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        String badgeId = this.packet.readString();

        if (!CustomBadges.isCustomBadgeId(badgeId)) {
            this.client.sendResponse(CustomBadgeResultComposer.failed(CustomBadges.ACTION_DELETE, new CustomBadgeException("not_found", "Badge not found.")));
            return;
        }

        try {
            CustomBadges.delete(this.client.getHabbo(), badgeId);
            this.client.sendResponse(CustomBadgeResultComposer.deleted(badgeId));
        } catch (CustomBadgeException e) {
            this.client.sendResponse(CustomBadgeResultComposer.failed(CustomBadges.ACTION_DELETE, e));
        }
    }
}
