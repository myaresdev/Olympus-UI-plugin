package com.myares.olympus.gram;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class GramCommentEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        int photoId = this.packet.readInt();
        String message = this.packet.readString();

        Gram.addComment(habbo, photoId, message);
        this.client.sendResponse(new GramCommentsComposer(photoId, Gram.comments(habbo, photoId)));

        GramPostStats stats = Gram.stats(habbo.getHabboInfo().getId(), photoId);

        if (stats != null) this.client.sendResponse(new GramPostUpdateComposer(stats));
    }
}
