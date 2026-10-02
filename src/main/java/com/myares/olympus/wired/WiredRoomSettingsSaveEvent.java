package com.myares.olympus.wired;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class WiredRoomSettingsSaveEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room == null || this.packet.bytesAvailable() < 8) return;

        int inspectMask = this.packet.readInt();
        int modifyMask = this.packet.readInt();

        if (!WiredAccess.canManage(room, habbo)) {
            WiredAccess.send(room, habbo);
            return;
        }

        WiredAccess.save(room, inspectMask, modifyMask);
    }
}
