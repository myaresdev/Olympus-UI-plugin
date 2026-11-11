package com.myares.olympus.rooms.paint;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.messages.outgoing.rooms.RoomPaintComposer;

/**
 * Packets 7020 (RoomRemoveBackground) and 7021 (RoomRemovePaint): the room goes back to the
 * default floor, wallpaper or landscape. Arcturus stores "0.0" for "no paint" and skips the
 * paint packet on enter; the reset sends "0.0" explicitly and the renderer turns it into the
 * hotel default surface (room.default.floor / room.default.wall in renderer-config.json).
 */
public final class RoomPaintReset {
    public static final int ROOM_REMOVE_BACKGROUND = 7020;
    public static final int ROOM_REMOVE_PAINT = 7021;

    public static final String NONE = "0.0";
    public static final String DEFAULT_FLOOR = NONE;
    public static final String DEFAULT_WALLPAPER = NONE;

    private RoomPaintReset() {
    }

    /* Returns false when the type is not one of floor / wallpaper / landscape. */
    public static boolean reset(Room room, String paintType) {
        String type = paintType == null ? "" : paintType.trim().toLowerCase();
        String clientValue;

        switch (type) {
            case "floor":
                room.setFloorPaint(NONE);
                clientValue = DEFAULT_FLOOR;
                break;
            case "wallpaper":
            case "wall":
                type = "wallpaper";
                room.setWallPaint(NONE);
                clientValue = DEFAULT_WALLPAPER;
                break;
            case "landscape":
                room.setBackgroundPaint(NONE);
                clientValue = NONE;
                break;
            default:
                return false;
        }

        room.setNeedsUpdate(true);
        room.sendComposer(new RoomPaintComposer(type, clientValue).compose());
        return true;
    }
}
