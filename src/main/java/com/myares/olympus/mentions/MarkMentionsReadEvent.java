package com.myares.olympus.mentions;

import com.eu.habbo.messages.incoming.MessageHandler;

public class MarkMentionsReadEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int userId = this.client.getHabbo().getHabboInfo().getId();
        int mode = this.packet.readInt();
        int mentionId = this.packet.readInt();

        /* 0 = all, 1 = one: anything else is a crafted packet, not a mark-all. */
        if (mode != 0 && mode != 1) return;
        if (mode == 1 && mentionId <= 0) return;

        MentionManager manager = MentionManager.get();

        if (!manager.tryAcquireMarkRead(userId, mode)) return;

        manager.markRead(userId, mode, mentionId);
    }
}
