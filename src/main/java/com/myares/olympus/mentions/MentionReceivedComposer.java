package com.myares.olympus.mentions;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class MentionReceivedComposer extends MessageComposer {
    private final HabboMention mention;

    public MentionReceivedComposer(HabboMention mention) {
        this.mention = mention;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(MentionManager.MENTION_RECEIVED);
        this.response.appendInt(this.mention.getId());
        this.response.appendInt(this.mention.getSenderUserId());
        this.response.appendString(this.mention.getSenderUsername());
        this.response.appendString(this.mention.getSenderFigure());
        this.response.appendInt(this.mention.getRoomId());
        this.response.appendString(this.mention.getRoomName());
        this.response.appendString(this.mention.getMessage());
        this.response.appendInt(this.mention.getMentionType());
        this.response.appendInt(this.mention.getTimestamp());

        return this.response;
    }
}
