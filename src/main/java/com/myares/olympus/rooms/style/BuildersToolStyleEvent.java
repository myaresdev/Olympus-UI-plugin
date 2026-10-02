package com.myares.olympus.rooms.style;

import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Client -> server: item id, alpha %, scale %, offset x %, offset y %, tint (0xRRGGBB or -1). */
public class BuildersToolStyleEvent extends MessageHandler {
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

        int itemId = this.packet.readInt();
        HabboItem item = room.getHabboItem(itemId);
        if (item == null) return;

        FurniStyle style = new FurniStyle(itemId, this.packet.readInt(), this.packet.readInt(),
                this.packet.readInt(), this.packet.readInt(), this.packet.readInt());

        FurniStyleManager.save(room, item, style, habbo);
    }
}
