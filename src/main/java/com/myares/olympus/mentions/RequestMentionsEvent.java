package com.myares.olympus.mentions;

import com.eu.habbo.Emulator;
import com.eu.habbo.messages.incoming.MessageHandler;

public class RequestMentionsEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int userId = this.client.getHabbo().getHabboInfo().getId();
        MentionManager manager = MentionManager.get();

        if (!manager.tryAcquireRequestList(userId)) return;

        this.client.sendResponse(new MentionsListComposer(manager.getMentions(userId, Emulator.getConfig().getInt("mentions.store.limit", 50))));
    }
}
