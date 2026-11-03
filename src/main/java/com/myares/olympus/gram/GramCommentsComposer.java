package com.myares.olympus.gram;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

public class GramCommentsComposer extends MessageComposer {
    private final int postId;
    private final List<GramComment> comments;

    public GramCommentsComposer(int postId, List<GramComment> comments) {
        this.postId = postId;
        this.comments = comments;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Gram.COMMENTS);
        this.response.appendInt(this.postId);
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
