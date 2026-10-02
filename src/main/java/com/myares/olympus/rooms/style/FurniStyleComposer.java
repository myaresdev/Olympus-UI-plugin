package com.myares.olympus.rooms.style;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.Collection;

public class FurniStyleComposer extends MessageComposer {
    private final Collection<FurniStyle> styles;

    public FurniStyleComposer(Collection<FurniStyle> styles) {
        this.styles = styles;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(FurniStyleManager.FURNI_STYLE);
        this.response.appendInt(this.styles.size());
        for (FurniStyle style : this.styles) {
            this.response.appendInt(style.itemId);
            this.response.appendInt(style.alpha);
            this.response.appendInt(style.scale);
            this.response.appendInt(style.offsetX);
            this.response.appendInt(style.offsetY);
            this.response.appendInt(style.tint);
        }
        return this.response;
    }
}
