package com.myares.olympus.rooms;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.achievements.AchievementManager;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.rooms.RoomBannedUsersComposer;

public class RoomRequestBannedUsersOwnerEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Room room = Emulator.getGameEnvironment().getRoomManager().getRoom(this.packet.readInt());

        if (!RoomSettingsAccess.canOpen(room, this.client.getHabbo())) return;

        this.client.sendResponse(new RoomBannedUsersComposer(room));

        if (!room.isOwner(this.client.getHabbo())) return;

        for (String name : new String[]{"SelfModChatFloodFilterSeen", "SelfModChatHearRangeSeen", "SelfModChatScrollSpeedSeen"}) {
            AchievementManager.progressAchievement(this.client.getHabbo(), Emulator.getGameEnvironment().getAchievementManager().getAchievement(name));
        }
    }
}
