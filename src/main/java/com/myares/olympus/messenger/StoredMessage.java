package com.myares.olympus.messenger;

import com.eu.habbo.messages.ServerMessage;

/** One private message as the client reads it: id, sender, type, text, metadata, unix time. */
public final class StoredMessage {
    public final long id;
    public final long conversationId;
    public final int senderId;
    public final int type;
    public final String message;
    public final String metadata;
    public final int createdAt;

    public StoredMessage(long id, long conversationId, int senderId, int type, String message, String metadata, int createdAt) {
        this.id = id;
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.type = type;
        this.message = message;
        this.metadata = metadata == null ? "" : metadata;
        this.createdAt = createdAt;
    }

    public void serialize(ServerMessage response) {
        response.appendInt((int) this.id);
        response.appendInt(this.senderId);
        response.appendInt(this.type);
        response.appendString(this.message);
        response.appendString(this.metadata);
        response.appendInt(this.createdAt);
    }
}
