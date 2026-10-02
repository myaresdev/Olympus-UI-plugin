package com.myares.olympus.wired;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/* The Monitor tab polls this every 250 ms while open; action 1 clears the logs. */
public class WiredMonitorRequestEvent extends MessageHandler {
    private static final int ACTION_CLEAR_LOGS = 1;

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room == null || !WiredAccess.canInspect(room, habbo)) return;

        int action = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : 0;

        if (action == ACTION_CLEAR_LOGS && WiredAccess.canModify(room, habbo)) {
            WiredMonitor.load(room).clearLogs();
        }

        this.client.sendResponse(new WiredMonitorDataComposer(room));
    }
}
