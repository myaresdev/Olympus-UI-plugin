package com.myares.olympus.gram;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class GramFeedComposer extends MessageComposer {
    private final GramFeedPage page;

    public GramFeedComposer(GramFeedPage page) {
        this.page = page;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Gram.FEED);
        this.response.appendInt(this.page.page);
        this.response.appendInt(this.page.userId);
        this.response.appendBoolean(this.page.hasMore);
        this.response.appendInt(this.page.posts.size());

        for (GramPost post : this.page.posts) {
            this.response.appendInt(post.postId);
            this.response.appendInt(post.userId);
            this.response.appendString(post.username);
            this.response.appendString(post.figure);
            this.response.appendInt(post.roomId);
            this.response.appendString(post.roomName);
            this.response.appendInt(post.timestamp);
            this.response.appendString(post.url);
            this.response.appendString(post.message);
            this.response.appendInt(post.likeCount);
            this.response.appendInt(post.commentCount);
            this.response.appendBoolean(post.likedByViewer);
        }

        return this.response;
    }
}
