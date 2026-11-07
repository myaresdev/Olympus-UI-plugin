package com.myares.olympus.messenger;

import com.eu.habbo.messages.ServerMessage;

/** A direct conversation in the list of the viewer: the peer, the last visible message and how many are unread. */
public final class ConversationSummary {
    public final long id;
    public final int participantId;
    public final String name;
    public final long lastMessageId;
    public final int unreadCount;
    public final int updatedAt;

    public ConversationSummary(long id, int participantId, String name, long lastMessageId, int unreadCount, int updatedAt) {
        this.id = id;
        this.participantId = participantId;
        this.name = name;
        this.lastMessageId = lastMessageId;
        this.unreadCount = unreadCount;
        this.updatedAt = updatedAt;
    }

    public void serialize(ServerMessage response) {
        response.appendInt((int) this.id);
        response.appendInt(OlympusMessenger.TYPE_DIRECT);
        response.appendInt(this.participantId);
        response.appendString(this.name);
        response.appendInt((int) this.lastMessageId);
        response.appendInt(this.unreadCount);
        response.appendInt(this.updatedAt);
    }
}
