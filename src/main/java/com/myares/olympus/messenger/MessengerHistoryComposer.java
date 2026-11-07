package com.myares.olympus.messenger;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class MessengerHistoryComposer extends MessageComposer {
    private final long conversationId;
    private final OlympusMessenger.HistoryPage page;

    public MessengerHistoryComposer(long conversationId, OlympusMessenger.HistoryPage page) {
        this.conversationId = conversationId;
        this.page = page;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OlympusMessenger.HISTORY);
        this.response.appendInt((int) this.conversationId);
        this.response.appendBoolean(this.page.hasMore);
        this.response.appendInt(this.page.messages.size());

        for (StoredMessage message : this.page.messages) message.serialize(this.response);

        return this.response;
    }
}
