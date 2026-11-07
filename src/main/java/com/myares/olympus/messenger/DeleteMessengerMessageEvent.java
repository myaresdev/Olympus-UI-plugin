package com.myares.olympus.messenger;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** int messageId: the sender takes back a message of the last two minutes; both sides drop it. */
public class DeleteMessengerMessageEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        long messageId = this.packet.readInt();
        int userId = habbo.getHabboInfo().getId();
        long conversationId = OlympusMessenger.deleteMessage(messageId, userId);

        if (conversationId == 0) return;

        this.client.sendResponse(new MessengerMessageDeletedComposer(conversationId, messageId));

        Habbo peer = OlympusMessenger.online(OlympusMessenger.peerOf(conversationId, userId));

        if (peer != null && peer.getClient() != null) peer.getClient().sendResponse(new MessengerMessageDeletedComposer(conversationId, messageId));
    }
}
