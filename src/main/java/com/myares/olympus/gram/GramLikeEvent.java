package com.myares.olympus.gram;

import com.eu.habbo.messages.incoming.MessageHandler;

public class GramLikeEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int postId = this.packet.readInt();
        boolean liked = this.packet.readBoolean();
        int viewerId = this.client.getHabbo().getHabboInfo().getId();

        if (Gram.postExists(postId)) Gram.setLike(viewerId, postId, liked);

        GramPostStats stats = Gram.stats(viewerId, postId);

        if (stats != null) this.client.sendResponse(new GramPostUpdateComposer(stats));
    }
}
