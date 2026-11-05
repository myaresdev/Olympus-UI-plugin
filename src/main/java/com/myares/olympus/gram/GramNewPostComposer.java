package com.myares.olympus.gram;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/** Pushed to every online player when a post is published; the post body is the same as in the feed page. */
public class GramNewPostComposer extends MessageComposer {
    private final GramPost post;
    private final boolean inHome;

    public GramNewPostComposer(GramPost post, boolean inHome) {
        this.post = post;
        this.inHome = inHome;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Gram.NEW_POST);
        GramFeedComposer.appendPost(this.response, this.post);
        this.response.appendBoolean(this.inHome);

        return this.response;
    }
}
