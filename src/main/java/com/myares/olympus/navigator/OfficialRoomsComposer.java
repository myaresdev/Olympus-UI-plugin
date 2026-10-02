package com.myares.olympus.navigator;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/**
 * Official {@code OfficialRooms} (438): a flat list of guest-room entries (type 2, each followed by the
 * room data the navigator search already uses), no ad room, no promoted folders.
 */
public class OfficialRoomsComposer extends MessageComposer {
    static final int TYPE_GUEST_ROOM = 2;

    private final List<Room> rooms;

    public OfficialRoomsComposer(List<Room> rooms) {
        this.rooms = rooms;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OfficialRooms.OFFICIAL_ROOMS);
        this.response.appendInt(this.rooms.size());

        int index = 0;
        for (Room room : this.rooms) {
            this.response.appendInt(index++);
            this.response.appendString(room.getName());
            this.response.appendString(room.getDescription());
            this.response.appendInt(1);
            this.response.appendString("");
            this.response.appendString("");
            this.response.appendInt(0);
            this.response.appendInt(room.getUserCount());
            this.response.appendInt(TYPE_GUEST_ROOM);
            room.serialize(this.response);
        }

        this.response.appendInt(0);
        this.response.appendInt(0);
        return this.response;
    }
}
