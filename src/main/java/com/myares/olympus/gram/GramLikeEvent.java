package com.myares.olympus.gram;

import com.eu.habbo.messages.incoming.MessageHandler;

public class GramLikeEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int photoId = this.packet.readInt();
        boolean liked = this.packet.readBoolean();
        int viewerId = this.client.getHabbo().getHabboInfo().getId();

        if (Gram.photoExists(photoId)) Gram.setLike(viewerId, photoId, liked);

        GramPostStats stats = Gram.stats(viewerId, photoId);

        if (stats != null) this.client.sendResponse(new GramPostUpdateComposer(stats));
    }
}
