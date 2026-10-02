package com.myares.olympus.rooms.walktile;

import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Client -> server: avatar height * 100 for the whole room (negative removes every walk tile). */
public class BuildersToolRoomWalkTileEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        Room room = habbo == null ? null : habbo.getHabboInfo().getCurrentRoom();
        if (room == null) return;

        if (!room.hasRights(habbo) && !habbo.hasPermission(Permission.ACC_ANYROOMOWNER)) return;

        int height100 = this.packet.readInt();

        WalkTileManager.setAll(room, height100 < 0 ? -1 : height100 / 100.0, habbo);
    }
}
