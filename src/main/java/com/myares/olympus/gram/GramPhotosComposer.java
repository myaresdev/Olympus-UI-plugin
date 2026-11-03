package com.myares.olympus.gram;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

public class GramPhotosComposer extends MessageComposer {
    private final List<GramPhoto> photos;

    public GramPhotosComposer(List<GramPhoto> photos) {
        this.photos = photos;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Gram.PHOTOS);
        this.response.appendInt(this.photos.size());

        for (GramPhoto photo : this.photos) {
            this.response.appendInt(photo.itemId);
            this.response.appendString(photo.url);
            this.response.appendInt(photo.timestamp);
        }

        return this.response;
    }
}
