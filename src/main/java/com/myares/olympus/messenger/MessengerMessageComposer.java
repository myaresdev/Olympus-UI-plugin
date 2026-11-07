package com.myares.olympus.messenger;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/** A message delivered live to the recipient: conversation id, then the message. */
public class MessengerMessageComposer extends MessageComposer {
    private final StoredMessage message;

    public MessengerMessageComposer(StoredMessage message) {
        this.message = message;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OlympusMessenger.MESSAGE);
        this.response.appendInt((int) this.message.conversationId);
        this.message.serialize(this.response);

        return this.response;
    }
}
