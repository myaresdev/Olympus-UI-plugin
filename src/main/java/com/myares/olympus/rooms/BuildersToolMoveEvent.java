package com.myares.olympus.rooms;

import com.eu.habbo.habbohotel.rooms.FurnitureMovementError;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomTile;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.generic.alerts.BubbleAlertComposer;
import com.eu.habbo.messages.outgoing.generic.alerts.BubbleAlertKeys;
import com.eu.habbo.messages.outgoing.rooms.items.FloorItemUpdateComposer;
import com.eu.habbo.plugin.events.furniture.FurnitureBuildheightEvent;
import com.eu.habbo.plugin.events.furniture.FurnitureMovedEvent;

/**
 * Nitro's UpdateFurniturePositionComposer (header 10019): the Builders Tool
 * sends item, x, y, z * 10000 and rotation. Arcturus has no handler for it
 * (Polaris does), so the window was a no-op here. Rights are the usual
 * canPlaceFurnitureAt; the requested height is pushed through the two plugin
 * hooks moveFurniTo already exposes, so the stacking rules stay the emulator's.
 * PluginManager.fireEvent invokes handler methods on the HabboPlugin instance,
 * so the @EventHandler methods live in OlympusUiPlugin and delegate here.
 */
public class BuildersToolMoveEvent extends MessageHandler {
    public static final int HEADER = 10019;
    private static final double MAX_HEIGHT = 40d;

    /* moveFurniTo fires both events synchronously on the handling thread. */
    private static final ThreadLocal<Double> REQUESTED_HEIGHT = new ThreadLocal<>();

    @Override
    public int getRatelimit() {
        return 100;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        Room room = habbo == null ? null : habbo.getHabboInfo().getCurrentRoom();
        if (room == null) return;

        int itemId = this.packet.readInt();
        if (itemId <= 0) return;

        HabboItem item = room.getHabboItem(itemId);
        if (item == null) return;

        int x = this.packet.readInt();
        int y = this.packet.readInt();
        double z = Math.max(0d, Math.min(MAX_HEIGHT, this.packet.readInt() / 10000.0));
        int rotation = this.packet.readInt();

        RoomTile tile = room.getLayout().getTile((short) x, (short) y);
        if (tile == null) return;

        FurnitureMovementError error = room.canPlaceFurnitureAt(item, habbo, tile, rotation);

        if (error == FurnitureMovementError.NONE) {
            REQUESTED_HEIGHT.set(z);
            try {
                error = room.moveFurniTo(item, tile, rotation, habbo, true, true);
            } finally {
                REQUESTED_HEIGHT.remove();
            }
        }

        if (error != FurnitureMovementError.NONE) {
            this.client.sendResponse(new BubbleAlertComposer(BubbleAlertKeys.FURNITURE_PLACEMENT_ERROR.key, error.errorCode));
            this.client.sendResponse(new FloorItemUpdateComposer(item));
        }
    }

    /* Free placement: the builder decides the height, so the stack checks step aside. */
    public static void onFurnitureMoved(FurnitureMovedEvent event) {
        if (REQUESTED_HEIGHT.get() != null) event.setPluginHelper(true);
    }

    /* Room.moveFurniTo adds the floor height back on top of the value we return. */
    public static void onFurnitureBuildheight(FurnitureBuildheightEvent event) {
        Double requested = REQUESTED_HEIGHT.get();
        if (requested == null) return;

        Room room = event.habbo.getHabboInfo().getCurrentRoom();
        double floor = room == null ? 0d : room.getLayout().getHeightAtSquare(event.furniture.getX(), event.furniture.getY());

        event.setNewHeight(Math.max(0d, requested - floor));
    }
}
