package com.myares.olympus.custombadges;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.custombadges.CustomBadges.CustomBadge;

import java.util.List;

public class CustomBadgeTextsComposer extends MessageComposer {
    private final List<CustomBadge> badges;

    public CustomBadgeTextsComposer(List<CustomBadge> badges) {
        this.badges = badges;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(CustomBadges.TEXTS);
        this.response.appendInt(this.badges.size());

        for (CustomBadge badge : this.badges) {
            this.response.appendString(badge.badgeId);
            this.response.appendString(badge.name);
            this.response.appendString(badge.description);
        }

        return this.response;
    }
}
