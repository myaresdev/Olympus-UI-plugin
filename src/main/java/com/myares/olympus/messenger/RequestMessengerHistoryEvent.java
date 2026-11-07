package com.myares.olympus.messenger;

import com.eu.habbo.messages.incoming.MessageHandler;

/** int conversationId, int beforeMessageId (0 = newest page), int limit. */
public class RequestMessengerHistoryEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        long conversationId = this.packet.readInt();
        long beforeMessageId = this.packet.readInt();
        int limit = this.packet.readInt();
        int viewerId = this.client.getHabbo().getHabboInfo().getId();

        if (conversationId <= 0 || OlympusMessenger.peerOf(conversationId, viewerId) == 0) return;

        this.client.sendResponse(new MessengerHistoryComposer(conversationId, OlympusMessenger.history(conversationId, viewerId, beforeMessageId, limit)));
    }
}
