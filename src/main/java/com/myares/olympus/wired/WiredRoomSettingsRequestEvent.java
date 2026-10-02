package com.myares.olympus.wired;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/* Sent by the client on every room entry: the answer decides whether the Wired Creator Tools icon shows up. */
public class WiredRoomSettingsRequestEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room == null) return;

        WiredAccess.send(room, habbo);
    }
}
