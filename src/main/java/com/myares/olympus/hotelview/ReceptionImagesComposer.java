package com.myares.olympus.hotelview;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/** The artwork folder as the scene editor's gallery needs it: whether this host has it, whether it takes uploads, its images. */
public class ReceptionImagesComposer extends MessageComposer {
    private final boolean available;
    private final boolean uploadEnabled;
    private final List<String> names;

    public ReceptionImagesComposer(boolean available, boolean uploadEnabled, List<String> names) {
        this.available = available;
        this.uploadEnabled = uploadEnabled;
        this.names = names;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(ReceptionImages.LIST);
        this.response.appendBoolean(this.available);
        this.response.appendBoolean(this.uploadEnabled);
        this.response.appendInt(ReceptionImages.MAX_BYTES);
        this.response.appendInt(this.names.size());
        for (String name : this.names) this.response.appendString(name);
        return this.response;
    }
}
