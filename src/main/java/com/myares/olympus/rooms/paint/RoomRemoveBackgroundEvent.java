package com.myares.olympus.rooms.paint;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.interactions.InteractionRoomAds;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.messages.incoming.MessageHandler;
import gnu.trove.map.hash.THashMap;

import java.util.ArrayList;
import java.util.List;

/**
 * The client sends no item id: the room has one background, so every room-ads item (the only
 * furni that paints an external image through a plane mask) loses its image.
 */
public class RoomRemoveBackgroundEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Room room = this.client.getHabbo().getHabboInfo().getCurrentRoom();
        if (room == null || !room.hasRights(this.client.getHabbo())) return;

        List<HabboItem> items = new ArrayList<>(room.getFloorItems());
        items.addAll(room.getWallItems());

        for (HabboItem item : items) {
            if (!(item instanceof InteractionRoomAds)) continue;

            InteractionRoomAds ads = (InteractionRoomAds) item;
            String imageUrl = ads.values.get("imageUrl");
            if (imageUrl == null || imageUrl.isEmpty()) continue;

            THashMap<String, String> oldValues = new THashMap<>(ads.values);
            ads.values.put("imageUrl", "");
            ads.setExtradata(ads.toExtraData());
            ads.needsUpdate(true);
            Emulator.getThreading().run(ads);
            room.updateItem(ads);
            ads.onCustomValuesSaved(room, this.client, oldValues);
        }
    }
}
