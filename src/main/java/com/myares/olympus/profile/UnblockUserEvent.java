package com.myares.olympus.profile;

import com.eu.habbo.messages.incoming.MessageHandler;

/** Header 1886: unblock a user by id. */
public class UnblockUserEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int targetId = this.packet.readInt();
        if (!UserBlocks.unblock(this.client.getHabbo().getHabboInfo().getId(), targetId)) return;

        this.client.sendResponse(new BlockResultComposer(BlockResultComposer.UNBLOCKED, targetId));
    }
}
