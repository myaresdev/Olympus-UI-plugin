package com.myares.olympus.wired;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class WiredRoomSettingsDataComposer extends MessageComposer {
    private final Room room;
    private final Habbo habbo;

    public WiredRoomSettingsDataComposer(Room room, Habbo habbo) {
        this.room = room;
        this.habbo = habbo;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(WiredAccess.WIRED_ROOM_SETTINGS_DATA);

        boolean canInspect = WiredAccess.canInspect(this.room, this.habbo);

        this.response.appendInt(this.room != null ? this.room.getId() : 0);
        this.response.appendInt(canInspect ? WiredAccess.inspectMask(this.room) : 0);
        this.response.appendInt(canInspect ? WiredAccess.modifyMask(this.room) : 0);
        this.response.appendBoolean(canInspect);
        this.response.appendBoolean(WiredAccess.canModify(this.room, this.habbo));
        this.response.appendBoolean(WiredAccess.canManage(this.room, this.habbo));

        return this.response;
    }
}
