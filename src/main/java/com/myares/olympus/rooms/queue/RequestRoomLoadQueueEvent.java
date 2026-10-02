package com.myares.olympus.rooms.queue;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomManager;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Replaces the stock {@code RequestRoomLoadEvent} (2312): same flow, but a full room parks the visitor
 * in {@link RoomQueue} instead of bouncing them with the "room full" error.
 */
public class RequestRoomLoadQueueEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int roomId = this.packet.readInt();
        String password = this.packet.readString();

        Habbo habbo = this.client.getHabbo();
        if (habbo.getHabboInfo().getLoadingRoom() != 0 || habbo.getHabboStats().roomEnterTimestamp + 1000 >= System.currentTimeMillis()) return;

        RoomManager roomManager = Emulator.getGameEnvironment().getRoomManager();
        Room target = roomManager.getRoom(roomId);

        if (RoomQueue.shouldQueue(target, habbo)) {
            RoomQueue.enqueue(habbo, target, password);
            return;
        }

        RoomQueue.leave(habbo, false);

        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room != null) {
            roomManager.logExit(habbo);
            room.removeHabbo(habbo, true);
            habbo.getHabboInfo().setCurrentRoom(null);
        }

        if (habbo.getRoomUnit() != null && habbo.getRoomUnit().isTeleporting) {
            habbo.getRoomUnit().isTeleporting = false;
        }

        roomManager.enterRoom(habbo, roomId, password);
    }
}
