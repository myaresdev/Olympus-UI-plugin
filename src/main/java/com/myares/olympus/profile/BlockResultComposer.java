package com.myares.olympus.profile;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/** Header 366: the result of a block change, 0 unblocked / 1 blocked, then the user id. */
public class BlockResultComposer extends MessageComposer {
    public static final int UNBLOCKED = 0;
    public static final int BLOCKED = 1;

    private final int result;
    private final int userId;

    public BlockResultComposer(int result, int userId) {
        this.result = result;
        this.userId = userId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(UserBlocks.BLOCK_RESULT);
        this.response.appendInt(this.result);
        this.response.appendInt(this.userId);
        return this.response;
    }
}
