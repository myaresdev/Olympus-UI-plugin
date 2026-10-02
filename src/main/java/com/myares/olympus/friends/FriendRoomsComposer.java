package com.myares.olympus.friends;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.messenger.MessengerBuddy;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.OlympusUiPlugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rooms where the requesting user's friends currently are. Unlike
 * RoomManager.getRoomsWithFriendsIn this does not filter on room rights:
 * the friends dock only shows where friends are, it does not grant access.
 */
public class FriendRoomsComposer extends MessageComposer {
    private final Habbo habbo;

    public FriendRoomsComposer(Habbo habbo) {
        this.habbo = habbo;
    }

    @Override
    protected ServerMessage composeInternal() {
        Map<Room, List<Integer>> rooms = new LinkedHashMap<>();

        for (MessengerBuddy buddy : this.habbo.getMessenger().getFriends().values()) {
            Habbo friend = Emulator.getGameEnvironment().getHabboManager().getHabbo(buddy.getId());

            if (friend == null || friend.getHabboInfo() == null) continue;

            Room room = friend.getHabboInfo().getCurrentRoom();

            if (room == null) continue;

            rooms.computeIfAbsent(room, r -> new ArrayList<>()).add(friend.getHabboInfo().getId());
        }

        this.response.init(OlympusUiPlugin.FRIEND_ROOMS);
        this.response.appendInt(rooms.size());

        for (Map.Entry<Room, List<Integer>> entry : rooms.entrySet()) {
            Room room = entry.getKey();
            this.response.appendInt(room.getId());
            this.response.appendString(room.getName());
            this.response.appendString(room.getOwnerName());
            this.response.appendInt(room.getUserCount());
            this.response.appendInt(room.getUsersMax());
            this.response.appendInt(entry.getValue().size());

            for (int friendId : entry.getValue()) {
                this.response.appendInt(friendId);
            }
        }

        return this.response;
    }
}
