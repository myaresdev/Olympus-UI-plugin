package com.myares.olympus.custombadges;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.custombadges.CustomBadges.CustomBadge;

import java.util.List;

public class CustomBadgesComposer extends MessageComposer {
    private final List<CustomBadge> badges;

    public CustomBadgesComposer(List<CustomBadge> badges) {
        this.badges = badges;
    }

    static void appendBadge(ServerMessage message, CustomBadge badge) {
        message.appendString(badge.badgeId);
        message.appendString(badge.name);
        message.appendString(badge.description);
        message.appendInt(badge.dateCreated);
        message.appendInt(badge.dateEdit);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(CustomBadges.LIST);
        this.response.appendInt(CustomBadges.maxPerUser());
        this.response.appendInt(CustomBadgeFile.MAX_BYTES);
        this.response.appendInt(CustomBadges.price());
        this.response.appendInt(CustomBadges.currencyType());
        this.response.appendInt(this.badges.size());

        for (CustomBadge badge : this.badges) appendBadge(this.response, badge);

        return this.response;
    }
}
