package com.myares.olympus.badges;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class BadgeInfoComposer extends MessageComposer {
    private final String badgeCode;
    private final int ownerCount;
    private final int rarityId;

    public BadgeInfoComposer(String badgeCode, int ownerCount, int rarityId) {
        this.badgeCode = badgeCode;
        this.ownerCount = ownerCount;
        this.rarityId = rarityId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(BadgeInfo.BADGE_INFO);
        this.response.appendInt(0);
        this.response.appendString(this.badgeCode);
        this.response.appendInt(this.ownerCount);
        this.response.appendInt(this.rarityId);
        return this.response;
    }
}
