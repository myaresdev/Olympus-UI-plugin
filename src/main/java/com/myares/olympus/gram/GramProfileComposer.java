package com.myares.olympus.gram;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class GramProfileComposer extends MessageComposer {
    private final GramProfile profile;

    public GramProfileComposer(GramProfile profile) {
        this.profile = profile;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Gram.PROFILE);
        this.response.appendInt(this.profile.userId);
        this.response.appendString(this.profile.username);
        this.response.appendString(this.profile.figure);
        this.response.appendString(this.profile.motto);
        this.response.appendInt(this.profile.postCount);
        this.response.appendInt(this.profile.followerCount);
        this.response.appendInt(this.profile.followingCount);
        this.response.appendBoolean(this.profile.followedByViewer);

        return this.response;
    }
}
