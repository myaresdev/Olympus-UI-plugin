package com.myares.olympus.profile;

import com.eu.habbo.messages.incoming.MessageHandler;

/** Header 697: block a user by id; the result packet is the only reply. */
public class BlockUserEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int targetId = this.packet.readInt();
        if (!UserBlocks.block(this.client.getHabbo().getHabboInfo().getId(), targetId)) return;

        this.client.sendResponse(new BlockResultComposer(BlockResultComposer.BLOCKED, targetId));
    }
}
