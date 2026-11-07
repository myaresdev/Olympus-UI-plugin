package com.myares.olympus.messenger;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** int conversationId: the caller empties the thread for himself; the reply is his fresh conversation list. */
public class ClearMessengerConversationEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        long conversationId = this.packet.readInt();
        int userId = habbo.getHabboInfo().getId();

        if (conversationId <= 0 || OlympusMessenger.peerOf(conversationId, userId) == 0) return;

        OlympusMessenger.clearConversation(conversationId, userId);

        this.client.sendResponse(new MessengerConversationsComposer(OlympusMessenger.conversations(userId)));
    }
}
