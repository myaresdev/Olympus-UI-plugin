package com.myares.olympus.messenger;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

public class MessengerConversationsComposer extends MessageComposer {
    private final List<ConversationSummary> conversations;

    public MessengerConversationsComposer(List<ConversationSummary> conversations) {
        this.conversations = conversations;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OlympusMessenger.CONVERSATIONS);
        this.response.appendInt(this.conversations.size());

        for (ConversationSummary conversation : this.conversations) conversation.serialize(this.response);

        return this.response;
    }
}
