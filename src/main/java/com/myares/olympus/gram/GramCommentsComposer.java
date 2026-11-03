package com.myares.olympus.gram;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

public class GramCommentsComposer extends MessageComposer {
    private final int photoId;
    private final List<GramComment> comments;

    public GramCommentsComposer(int photoId, List<GramComment> comments) {
        this.photoId = photoId;
        this.comments = comments;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Gram.COMMENTS);
        this.response.appendInt(this.photoId);
        this.response.appendInt(this.comments.size());

        for (GramComment comment : this.comments) {
            this.response.appendInt(comment.id);
            this.response.appendInt(comment.userId);
            this.response.appendString(comment.username);
            this.response.appendString(comment.figure);
            this.response.appendString(comment.message);
            this.response.appendInt(comment.timestamp);
            this.response.appendBoolean(comment.canDelete);
        }

        return this.response;
    }
}
