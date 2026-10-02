package com.myares.olympus.friends;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.OlympusUiPlugin;

/** Header 4088 (Nitro FRIEND_TYPING): int senderId, boolean isTyping. */
public class FriendTypingComposer extends MessageComposer {
    private final int senderId;
    private final boolean typing;

    public FriendTypingComposer(int senderId, boolean typing) {
        this.senderId = senderId;
        this.typing = typing;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OlympusUiPlugin.FRIEND_TYPING);
        this.response.appendInt(this.senderId);
        this.response.appendBoolean(this.typing);

        return this.response;
    }
}
