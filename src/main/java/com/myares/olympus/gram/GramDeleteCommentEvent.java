package com.myares.olympus.gram;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class GramDeleteCommentEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        int commentId = this.packet.readInt();
        int postId = Gram.deleteComment(habbo, commentId);

        if (postId == 0) return;

        this.client.sendResponse(new GramCommentsComposer(postId, Gram.comments(habbo, postId)));

        GramPostStats stats = Gram.stats(habbo.getHabboInfo().getId(), postId);

        if (stats != null) this.client.sendResponse(new GramPostUpdateComposer(stats));
    }
}
