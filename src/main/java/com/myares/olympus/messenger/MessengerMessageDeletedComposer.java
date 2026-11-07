package com.myares.olympus.messenger;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/** Both sides drop the bubble: conversation id, message id. */
public class MessengerMessageDeletedComposer extends MessageComposer {
    private final long conversationId;
    private final long messageId;

    public MessengerMessageDeletedComposer(long conversationId, long messageId) {
        this.conversationId = conversationId;
        this.messageId = messageId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OlympusMessenger.MESSAGE_DELETED);
        this.response.appendInt((int) this.conversationId);
        this.response.appendInt((int) this.messageId);

        return this.response;
    }
}
