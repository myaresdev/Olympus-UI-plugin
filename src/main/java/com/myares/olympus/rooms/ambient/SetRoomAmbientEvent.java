package com.myares.olympus.rooms.ambient;

import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

import java.util.ArrayList;
import java.util.List;

/** Client -> server: the ambient of the current room, in the layout of RoomAmbientManager; saved and broadcast to the room. */
public class SetRoomAmbientEvent extends MessageHandler {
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

        boolean enabled = this.packet.readInt() == 1;
        int mode = this.packet.readInt();
        RoomAmbient.Grade fixed = readGrade();

        /* The count comes from the client: never loop past the cap. */
        int count = Math.max(0, Math.min(RoomAmbient.MAX_KEYFRAMES, this.packet.readInt()));
        List<RoomAmbient.Keyframe> keyframes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int minute = this.packet.readInt();
            keyframes.add(new RoomAmbient.Keyframe(minute, readGrade()));
        }

        RoomAmbientManager.save(room, new RoomAmbient(room.getId(), enabled, mode, fixed, keyframes), habbo);
    }

    private RoomAmbient.Grade readGrade() {
        int color = this.packet.readInt();
        int brightness = this.packet.readInt();
        int saturation = this.packet.readInt();
        return new RoomAmbient.Grade(color, brightness, saturation, this.packet.readInt());
    }
}
