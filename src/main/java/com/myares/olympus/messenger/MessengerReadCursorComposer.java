package com.myares.olympus.messenger;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class MessengerReadCursorComposer extends MessageComposer {
    private final long conversationId;
    private final int readerId;
    private final long messageId;

    public MessengerReadCursorComposer(long conversationId, int readerId, long messageId) {
        this.conversationId = conversationId;
        this.readerId = readerId;
        this.messageId = messageId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OlympusMessenger.READ_CURSOR);
        this.response.appendInt((int) this.conversationId);
        this.response.appendInt(this.readerId);
        this.response.appendInt((int) this.messageId);

        return this.response;
    }
}
