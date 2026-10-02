package com.myares.olympus.rooms;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.rooms.RoomSettingsComposer;

public class RequestRoomSettingsOwnerEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Room room = Emulator.getGameEnvironment().getRoomManager().getRoom(this.packet.readInt());

        if (!RoomSettingsAccess.canOpen(room, this.client.getHabbo())) return;

        this.client.sendResponse(new RoomSettingsComposer(room));
    }
}
