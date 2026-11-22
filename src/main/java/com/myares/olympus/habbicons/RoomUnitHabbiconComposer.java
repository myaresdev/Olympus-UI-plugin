package com.myares.olympus.habbicons;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/* ROOM_UNIT_HABBICON (9410): the room unit that used a habbicon, and which one. */
public class RoomUnitHabbiconComposer extends MessageComposer {
    public static final int HEADER = 9410;

    private final int roomUnitId;
    private final int habbiconId;

    public RoomUnitHabbiconComposer(int roomUnitId, int habbiconId) {
        this.roomUnitId = roomUnitId;
        this.habbiconId = habbiconId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(HEADER);
        write(this.response, this.roomUnitId, this.habbiconId);

        return this.response;
    }

    static void write(ServerMessage message, int roomUnitId, int habbiconId) {
        message.appendInt(roomUnitId);
        message.appendInt(habbiconId);
    }
}
