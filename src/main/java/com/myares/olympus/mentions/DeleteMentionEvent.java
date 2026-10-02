package com.myares.olympus.mentions;

import com.eu.habbo.messages.incoming.MessageHandler;

public class DeleteMentionEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int userId = this.client.getHabbo().getHabboInfo().getId();
        int mentionId = this.packet.readInt();

        if (mentionId <= 0) return;

        MentionManager manager = MentionManager.get();

        if (!manager.tryAcquireDelete(userId)) return;

        manager.delete(userId, mentionId);
    }
}
