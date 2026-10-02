package com.myares.olympus.wired;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomTile;
import com.eu.habbo.habbohotel.rooms.RoomTileState;
import com.eu.habbo.habbohotel.rooms.RoomUnit;
import com.eu.habbo.habbohotel.rooms.RoomUserRotation;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.rooms.users.RoomUserStatusComposer;

/* Inspection tab: editing @position_x / @position_y / @direction of a selected user, bot or pet. */
public class WiredUserInspectMoveEvent extends MessageHandler {
    public static final int WIRED_USER_INSPECT_MOVE = 10027;

    @Override
    public int getRatelimit() {
        return 100;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room == null || room.getLayout() == null || this.packet.bytesAvailable() < 16) return;
        if (!WiredAccess.canModify(room, habbo)) return;

        int roomUnitId = this.packet.readInt();
        int x = this.packet.readInt();
        int y = this.packet.readInt();
        int direction = ((this.packet.readInt() % 8) + 8) % 8;

        RoomUnit roomUnit = findUnit(room, roomUnitId);
        if (roomUnit == null || roomUnit.getCurrentLocation() == null) return;

        RoomUserRotation rotation = RoomUserRotation.fromValue(direction);
        boolean positionChanged = roomUnit.getX() != x || roomUnit.getY() != y;

        if (positionChanged) {
            RoomTile tile = room.getLayout().getTile((short) x, (short) y);
            if (tile == null || tile.state == RoomTileState.INVALID || tile.state == RoomTileState.BLOCKED) return;

            double z = tile.getStackHeight() + (tile.state == RoomTileState.SIT ? -0.5 : 0);
            roomUnit.setRotation(rotation);
            room.teleportRoomUnitToLocation(roomUnit, (short) x, (short) y, z);
            return;
        }

        if (roomUnit.getBodyRotation() != rotation) {
            roomUnit.setRotation(rotation);
            room.sendComposer(new RoomUserStatusComposer(roomUnit).compose());
        }
    }

    private static RoomUnit findUnit(Room room, int roomUnitId) {
        if (roomUnitId <= 0) return null;

        for (RoomUnit roomUnit : room.getRoomUnits()) {
            if (roomUnit != null && roomUnit.getId() == roomUnitId) return roomUnit;
        }

        return null;
    }
}
