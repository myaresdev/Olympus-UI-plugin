package com.myares.olympus.profile;

import com.eu.habbo.messages.incoming.MessageHandler;

/** Header 485: the client asks for the whole block list once the session data is known. */
public class GetBlockedUsersEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        this.client.sendResponse(new BlockListComposer(UserBlocks.of(this.client.getHabbo().getHabboInfo().getId())));
    }
}
