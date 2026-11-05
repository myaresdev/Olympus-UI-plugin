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

        for (GramPost post : this.page.posts) appendPost(this.response, post);

        return this.response;
    }

    static void appendPost(ServerMessage response, GramPost post) {
        response.appendInt(post.postId);
        response.appendInt(post.userId);
        response.appendString(post.username);
        response.appendString(post.figure);
        response.appendInt(post.roomId);
        response.appendString(post.roomName);
        response.appendInt(post.timestamp);
        response.appendString(post.url);
        response.appendString(post.message);
        response.appendInt(post.likeCount);
        response.appendInt(post.commentCount);
        response.appendBoolean(post.likedByViewer);
    }
}
