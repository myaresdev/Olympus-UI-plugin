package com.myares.olympus.rooms.walktile;

import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Client -> server: tile x, tile y, avatar height * 100 (negative removes the walk tile). */
public class BuildersToolWalkTileEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 100;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        Room room = habbo == null ? null : habbo.getHabboInfo().getCurrentRoom();
        if (room == null) return;

        if (!room.hasRights(habbo) && !habbo.hasPermission(Permission.ACC_ANYROOMOWNER)) return;

        short x = this.packet.readInt().shortValue();
        short y = this.packet.readInt().shortValue();
        int height100 = this.packet.readInt();

        WalkTileManager.set(room, x, y, height100 < 0 ? -1 : height100 / 100.0, habbo);
    }
}
