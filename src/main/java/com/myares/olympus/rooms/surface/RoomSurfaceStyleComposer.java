package com.myares.olympus.rooms.surface;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class RoomSurfaceStyleComposer extends MessageComposer {
    private final RoomSurfaceStyle style;

    public RoomSurfaceStyleComposer(RoomSurfaceStyle style) {
        this.style = style;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(RoomSurfaceStyleManager.ROOM_SURFACE_STYLE);
        this.response.appendInt(this.style.floorAlpha);
        this.response.appendInt(this.style.floorTint);
        this.response.appendInt(this.style.wallAlpha);
        this.response.appendInt(this.style.wallTint);
        this.response.appendInt(this.style.backgroundColor);
        return this.response;
    }
}
