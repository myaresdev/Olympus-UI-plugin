package com.myares.olympus.rooms.style;

import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.myares.olympus.rooms.walktile.WalkTileManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Client -> server: mask, alpha %, scale %, offset x %, offset y %, tint.
 * Only the masked fields are copied onto every floor item of the room; the
 * others keep whatever each item already had.
 */
public class BuildersToolRoomStyleEvent extends MessageHandler {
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

        int mask = this.packet.readInt();
        FurniStyle patch = new FurniStyle(0, this.packet.readInt(), this.packet.readInt(),
                this.packet.readInt(), this.packet.readInt(), this.packet.readInt());
        if (mask == 0) return;

        Map<Integer, FurniStyle> existing = FurniStyleManager.stylesByItem(room);
        List<FurniStyle> merged = new ArrayList<>();
        for (HabboItem item : room.getFloorItems()) {
            if (WalkTileManager.isWalkTile(item)) continue;

            FurniStyle base = existing.getOrDefault(item.getId(), FurniStyle.defaults(item.getId()));
            merged.add(FurniStyleManager.merge(base, patch, mask));
        }

        FurniStyleManager.saveAll(room, merged, habbo);
    }
}
