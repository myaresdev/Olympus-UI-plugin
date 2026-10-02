package com.myares.olympus.rooms.queue;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.outgoing.hotelview.HotelViewComposer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Waiting list for full rooms. The emulator answers a full room with {@code ROOM_ERROR_GUESTROOM_FULL};
 * here the visitor is parked instead, told the position with {@link RoomQueueStatusComposer}, and let in
 * through the regular {@code RoomManager.enterRoom} as soon as somebody leaves.
 */
public final class RoomQueue {
    private static final Logger LOGGER = LoggerFactory.getLogger(RoomQueue.class);

    public static final int REQUEST_ROOM_LOAD = 2312;
    public static final int CHANGE_QUEUE = 3093;

    /* UserExitRoomEvent fires before the room drops the leaver: the user count is still full. */
    private static final long ADMIT_DELAY_MS = 500;

    private static final RoomQueueState STATE = new RoomQueueState();

    private RoomQueue() {
    }

    public static boolean shouldQueue(Room room, Habbo habbo) {
        return room != null
                && !room.isBanned(habbo)
                && room.getUserCount() >= room.getUsersMax()
                && !habbo.hasPermission(Permission.ACC_FULLROOMS)
                && !room.hasRights(habbo);
    }

    public static void enqueue(Habbo habbo, Room room, String password) {
        boolean club = habbo.getHabboStats().hasActiveClub();
        RoomQueueState.Ahead ahead = STATE.enqueue(room.getId(), habbo.getHabboInfo().getId(), club, password);
        habbo.getClient().sendResponse(new RoomQueueStatusComposer(room.getId(), ahead));
    }

    /** Drops the user from any list; {@code hotelView} sends them back to the landing when they chose to leave. */
    public static void leave(Habbo habbo, boolean hotelView) {
        Integer roomId = STATE.remove(habbo.getHabboInfo().getId());
        if (roomId == null) return;

        if (hotelView && habbo.getClient() != null) habbo.getClient().sendResponse(new HotelViewComposer());
        refresh(roomId);
    }

    public static void onSlotFreed(Room room) {
        if (room == null || STATE.size(room.getId()) == 0) return;
        Emulator.getThreading().run(() -> admit(room.getId()), ADMIT_DELAY_MS);
    }

    static int waiting(int roomId) {
        return STATE.size(roomId);
    }

    private static void admit(int roomId) {
        Room room = Emulator.getGameEnvironment().getRoomManager().getRoom(roomId);

        while (STATE.size(roomId) > 0 && (room == null || room.getUserCount() < room.getUsersMax())) {
            RoomQueueState.Entry next = STATE.pollNext(roomId);
            if (next == null) break;

            Habbo habbo = Emulator.getGameEnvironment().getHabboManager().getHabbo(next.userId);
            if (habbo == null || habbo.getClient() == null || habbo.getHabboInfo().getCurrentRoom() != null) continue;

            try {
                habbo.getHabboInfo().setLoadingRoom(0);
                Emulator.getGameEnvironment().getRoomManager().enterRoom(habbo, roomId, next.password);
            } catch (Exception e) {
                LOGGER.error("Olympus UI -> could not admit {} from the queue of room {}", next.userId, roomId, e);
            }

            room = Emulator.getGameEnvironment().getRoomManager().getRoom(roomId);
        }

        refresh(roomId);
    }

    private static void refresh(int roomId) {
        List<Integer> users = STATE.users(roomId);
        for (int userId : users) {
            Habbo habbo = Emulator.getGameEnvironment().getHabboManager().getHabbo(userId);
            RoomQueueState.Ahead ahead = STATE.ahead(roomId, userId);
            if (habbo == null || habbo.getClient() == null || ahead == null) continue;

            habbo.getClient().sendResponse(new RoomQueueStatusComposer(roomId, ahead));
        }
    }
}
