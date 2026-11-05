package com.myares.olympus.gram;

import com.eu.habbo.messages.incoming.MessageHandler;

/** Follows or unfollows a user; the reply is that user's fresh profile header. */
public class GramFollowEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int userId = this.packet.readInt();
        boolean follow = this.packet.readBoolean();
        int viewerId = this.client.getHabbo().getHabboInfo().getId();

        Gram.setFollow(viewerId, userId, follow);

        GramProfile profile = Gram.profile(viewerId, userId);

        if (profile != null) this.client.sendResponse(new GramProfileComposer(profile));
    }
}
