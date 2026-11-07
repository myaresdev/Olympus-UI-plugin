package com.myares.olympus.messenger;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.modtool.WordFilter;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * int conversationId (0 = let the server find it), int recipientId, int confirmationId, int type,
 * string message, string metadata. Same guards as Arcturus' own private chat (talk ban, 750 ms flood,
 * friendship, word filter), then the row, the ack to the sender and the live copy to the recipient
 * when he is online; offline he reads it as unread history at the next login.
 */
public class SendMessengerMessageEvent extends MessageHandler {
    private static final long FLOOD_MILLIS = 750;

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        long conversationId = this.packet.readInt();
        int recipientId = this.packet.readInt();
        int confirmationId = this.packet.readInt();
        int type = this.packet.readInt();
        String message = this.packet.readString();
        String metadata = this.packet.readString();
        int senderId = habbo.getHabboInfo().getId();

        if (!habbo.getHabboStats().allowTalk()) {
            this.client.sendResponse(new MessengerMessageFailedComposer(confirmationId, OlympusMessenger.ERROR_MUTED));
            return;
        }

        long millis = System.currentTimeMillis();

        if (millis - habbo.getHabboStats().lastChat < FLOOD_MILLIS) {
            this.client.sendResponse(new MessengerMessageFailedComposer(confirmationId, OlympusMessenger.ERROR_MUTED));
            return;
        }

        if (conversationId > 0 && recipientId <= 0) recipientId = OlympusMessenger.peerOf(conversationId, senderId);

        if (recipientId <= 0 || recipientId == senderId || habbo.getMessenger().getFriend(recipientId) == null) {
            this.client.sendResponse(new MessengerMessageFailedComposer(confirmationId, OlympusMessenger.ERROR_NOT_FRIEND));
            return;
        }

        if (message == null || message.trim().isEmpty() || message.length() > OlympusMessenger.MAX_MESSAGE_LENGTH || metadata.length() > OlympusMessenger.MAX_METADATA_LENGTH) {
            this.client.sendResponse(new MessengerMessageFailedComposer(confirmationId, OlympusMessenger.ERROR_INVALID));
            return;
        }

        habbo.getHabboStats().lastChat = millis;

        if (WordFilter.ENABLED_FRIENDCHAT) message = Emulator.getGameEnvironment().getWordFilter().filter(message, habbo);

        if (conversationId <= 0 || OlympusMessenger.peerOf(conversationId, senderId) != recipientId) conversationId = OlympusMessenger.directConversation(senderId, recipientId);

        StoredMessage stored = conversationId > 0 ? OlympusMessenger.store(conversationId, senderId, type, message, metadata) : null;

        if (stored == null) {
            this.client.sendResponse(new MessengerMessageFailedComposer(confirmationId, OlympusMessenger.ERROR_INVALID));
            return;
        }

        this.client.sendResponse(new MessengerMessageAckComposer(confirmationId, stored));

        Habbo recipient = OlympusMessenger.online(recipientId);

        if (recipient != null && recipient.getClient() != null) recipient.getClient().sendResponse(new MessengerMessageComposer(stored));
    }
}
