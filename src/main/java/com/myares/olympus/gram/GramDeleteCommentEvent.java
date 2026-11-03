package com.myares.olympus.gram;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class GramDeleteCommentEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        int commentId = this.packet.readInt();
        int photoId = Gram.deleteComment(habbo, commentId);

        if (photoId == 0) return;

        this.client.sendResponse(new GramCommentsComposer(photoId, Gram.comments(habbo, photoId)));

        GramPostStats stats = Gram.stats(habbo.getHabboInfo().getId(), photoId);

        if (stats != null) this.client.sendResponse(new GramPostUpdateComposer(stats));
    }
}
