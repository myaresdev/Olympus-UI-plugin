package com.myares.olympus.badges;

import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestBadgeLeaderboardEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        this.client.sendResponse(new BadgeLeaderboardComposer(BadgeLeaderboard.snapshot(), this.client.getHabbo().getHabboInfo().getId()));
    }
}
