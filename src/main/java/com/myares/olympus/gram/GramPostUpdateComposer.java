package com.myares.olympus.gram;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class GramPostUpdateComposer extends MessageComposer {
    private final GramPostStats stats;

    public GramPostUpdateComposer(GramPostStats stats) {
        this.stats = stats;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Gram.POST_UPDATE);
        this.response.appendInt(this.stats.photoId);
        this.response.appendInt(this.stats.likeCount);
        this.response.appendInt(this.stats.commentCount);
        this.response.appendBoolean(this.stats.likedByViewer);

        return this.response;
    }
}
