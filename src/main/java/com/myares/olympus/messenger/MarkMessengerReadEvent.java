package com.myares.olympus.messenger;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** int conversationId, int messageId: the reader got this far; the peer sees the cursor move. */
public class MarkMessengerReadEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        long conversationId = this.packet.readInt();
        long messageId = this.packet.readInt();
        int readerId = habbo.getHabboInfo().getId();

        if (conversationId <= 0 || messageId <= 0) return;

        int peerId = OlympusMessenger.peerOf(conversationId, readerId);

        if (peerId == 0 || !OlympusMessenger.markRead(conversationId, readerId, messageId)) return;

        Habbo peer = OlympusMessenger.online(peerId);

        if (peer != null && peer.getClient() != null) peer.getClient().sendResponse(new MessengerReadCursorComposer(conversationId, readerId, messageId));
    }
}
