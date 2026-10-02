package com.myares.olympus.profile;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/** Header 2649: the ids the session blocks; the client replaces its whole cache with this list. */
public class BlockListComposer extends MessageComposer {
    private final List<Integer> blockedUserIds;

    public BlockListComposer(List<Integer> blockedUserIds) {
        this.blockedUserIds = blockedUserIds;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(UserBlocks.BLOCK_LIST);
        this.response.appendInt(this.blockedUserIds.size());
        for (int userId : this.blockedUserIds) {
            this.response.appendInt(userId);
        }
        return this.response;
    }
}
