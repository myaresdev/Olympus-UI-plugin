package com.myares.olympus.habbicons;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * USE_HABBICON (9417): the player picked a habbicon in the chat bar. Arcturus has no such packet, so
 * the plugin relays it to the room as ROOM_UNIT_HABBICON and Olympus-UI draws it above the avatar.
 * It counts as talking: a muted player or a muted room shows nothing.
 */
public class UseHabbiconEvent extends MessageHandler {
    public static final int HEADER = 9417;

    static final int MAX_HABBICON_ID = 1000000;

    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        int habbiconId = this.packet.readInt();
        if (!isHabbiconId(habbiconId)) return;

        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room == null || habbo.getRoomUnit() == null || !habbo.getRoomUnit().isInRoom()) return;
        if (!habbo.getHabboStats().allowTalk() || room.isMuted(habbo)) return;

        room.sendComposer(new RoomUnitHabbiconComposer(habbo.getRoomUnit().getId(), habbiconId).compose());
    }

    static boolean isHabbiconId(int habbiconId) {
        return habbiconId > 0 && habbiconId <= MAX_HABBICON_ID;
    }
}
