package com.myares.olympus.badges;

import com.eu.habbo.messages.incoming.MessageHandler;

public class GetBadgeInfoEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        String badgeCode = this.packet.readString();

        if (badgeCode == null || badgeCode.isEmpty() || badgeCode.length() > BadgeInfo.MAX_CODE_LENGTH) return;

        int owners = BadgeInfo.countOwners(badgeCode);
        this.client.sendResponse(new BadgeInfoComposer(badgeCode, owners, BadgeInfo.rarityOf(badgeCode, owners)));
    }
}
