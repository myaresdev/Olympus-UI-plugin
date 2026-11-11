package com.myares.olympus.rooms.surface;

import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Client -> server: floor alpha %, floor tint, wall alpha %, wall tint; saved and broadcast to the room. */
public class SetRoomSurfaceStyleEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        Room room = habbo == null ? null : habbo.getHabboInfo().getCurrentRoom();
        if (room == null) return;

        if (!room.hasRights(habbo) && !habbo.hasPermission(Permission.ACC_ANYROOMOWNER)) return;

        RoomSurfaceStyle style = new RoomSurfaceStyle(room.getId(), this.packet.readInt(), this.packet.readInt(),
                this.packet.readInt(), this.packet.readInt());
        RoomSurfaceStyleManager.save(room, style, habbo);
    }
}
