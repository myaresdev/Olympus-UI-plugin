package com.myares.olympus.messenger;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/** The sender's copy got its row: confirmation id of the client, conversation, message id, unix time. */
public class MessengerMessageAckComposer extends MessageComposer {
    private final int confirmationId;
    private final StoredMessage message;

    public MessengerMessageAckComposer(int confirmationId, StoredMessage message) {
        this.confirmationId = confirmationId;
        this.message = message;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OlympusMessenger.MESSAGE_ACK);
        this.response.appendInt(this.confirmationId);
        this.response.appendInt((int) this.message.conversationId);
        this.response.appendInt((int) this.message.id);
        this.response.appendInt(this.message.createdAt);

        return this.response;
    }
}
