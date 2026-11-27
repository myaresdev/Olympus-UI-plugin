package com.myares.olympus.rooms.floorplan;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.CustomRoomLayout;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomLayout;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.incoming.Incoming;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.incoming.floorplaneditor.FloorPlanEditorSaveEvent;
import com.eu.habbo.messages.outgoing.generic.alerts.BubbleAlertComposer;
import com.eu.habbo.messages.outgoing.generic.alerts.BubbleAlertKeys;
import com.eu.habbo.messages.outgoing.generic.alerts.GenericAlertComposer;
import com.eu.habbo.messages.outgoing.rooms.ForwardToRoomComposer;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.StringJoiner;

/**
 * Replaces the stock floor plan save (header 875), which refused any plan that
 * touched a tile under a furni. Here a furni follows its tile when the height
 * changes; when its tile is removed the client's last field decides: true sends
 * it back to its owner's inventory, false leaves it where it stands. Everything
 * else (permissions, map checks, how the layout is stored and the room reloaded)
 * is the stock handler's.
 */
public class FloorPlanSaveEvent extends MessageHandler {
    public static final int HEADER = Incoming.FloorPlanEditorSaveEvent;

    static final String DOOR_OUTSIDE_MAP = "${notification.floorplan_editor.error.message.entry_tile_outside_map}";
    static final String DOOR_NOT_ON_TILE = "${notification.floorplan_editor.error.message.entry_not_on_tile}";

    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (!habbo.hasPermission(Permission.ACC_FLOORPLAN_EDITOR)) {
            this.client.sendResponse(new GenericAlertComposer(Emulator.getTexts().getValue("floorplan.permission")));
            return;
        }

        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room == null) return;

        if (room.getOwnerId() != habbo.getHabboInfo().getId() && !habbo.hasPermission(Permission.ACC_ANYROOMOWNER)) return;

        StringJoiner errors = new StringJoiner("<br />");
        String map = this.packet.readString().replace("X", "x");
        /* The rows as RoomLayout.parse reads them. */
        String[] mapRows = map.replace("\n", "").split("\r");
        int firstRowSize = mapRows[0].length();

        if (Emulator.getConfig().getBoolean("hotel.room.floorplan.check.enabled")) {
            if (!map.matches("[a-zA-Z0-9\r]+")) errors.add("${notification.floorplan_editor.error.title}");

            for (int row = 0; row < mapRows.length; row++) {
                if (mapRows[row].length() != firstRowSize) {
                    errors.add(Emulator.getTexts().getValue("olympus.floorplan.uneven_rows", "La riga %row% ha una lunghezza diversa dalla riga 1.")
                            .replace("%row%", Integer.toString(row + 1)));
                    break;
                }
            }

            if (map.replace("x", "").replace("\r", "").isEmpty()) {
                errors.add("${notification.floorplan_editor.error.message.effective_height_is_0}");
            }

            if (map.length() > FloorPlanEditorSaveEvent.MAXIMUM_FLOORPLAN_SIZE) {
                errors.add("${notification.floorplan_editor.error.message.too_large_area}");
            }

            if (mapRows.length > FloorPlanEditorSaveEvent.MAXIMUM_FLOORPLAN_WIDTH_LENGTH) {
                errors.add("${notification.floorplan_editor.error.message.too_large_height}");
            } else if (Arrays.stream(mapRows).anyMatch(row -> row.length() > FloorPlanEditorSaveEvent.MAXIMUM_FLOORPLAN_WIDTH_LENGTH || row.isEmpty())) {
                errors.add("${notification.floorplan_editor.error.message.too_large_width}");
            }

            if (errors.length() > 0) {
                sendError(errors.toString());
                return;
            }
        }

        int doorX = this.packet.readInt();
        int doorY = this.packet.readInt();

        /* Checked here and not after the layout is parsed: by then the furni of the removed tiles are gone. */
        String doorError = doorError(mapRows, doorX, doorY);
        if (doorError != null) errors.add(doorError);

        int doorRotation = this.packet.readInt();
        if (doorRotation < 0 || doorRotation > 7) {
            errors.add("${notification.floorplan_editor.error.message.invalid_entry_tile_direction}");
        }

        int wallSize = this.packet.readInt();
        if (wallSize < -2 || wallSize > 1) {
            errors.add("${notification.floorplan_editor.error.message.invalid_wall_thickness}");
        }

        int floorSize = this.packet.readInt();
        if (floorSize < -2 || floorSize > 1) {
            errors.add("${notification.floorplan_editor.error.message.invalid_floor_thickness}");
        }

        int wallHeight = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : -1;
        if (wallHeight < -1 || wallHeight > 15) {
            errors.add("${notification.floorplan_editor.error.message.invalid_walls_fixed_height}");
        }

        /* A client that predates the choice stops after the wall height: its furni stay where they are. */
        boolean pickUpFurniOfRemovedTiles = this.packet.bytesAvailable() >= 1 && this.packet.readBoolean();

        if (errors.length() > 0) {
            sendError(errors.toString());
            return;
        }

        /* Before the layout changes: picking up a furni still reads the tiles it stood on. */
        map = settleFurni(room, map, pickUpFurniOfRemovedTiles);

        RoomLayout layout = room.getLayout();

        if (layout instanceof CustomRoomLayout) {
            layout.setDoorX((short) doorX);
            layout.setDoorY((short) doorY);
            layout.setDoorDirection(doorRotation);
            layout.setHeightmap(map);
            layout.parse();

            /* RoomLayout.parse is the emulator's: a build that reads the rows differently must not store a room without a door. */
            if (layout.getDoorTile() == null) {
                sendError(DOOR_NOT_ON_TILE);
                ((CustomRoomLayout) layout).needsUpdate(false);
                Emulator.getGameEnvironment().getRoomManager().unloadRoom(room);
                return;
            }

            ((CustomRoomLayout) layout).needsUpdate(true);
            Emulator.getThreading().run((CustomRoomLayout) layout);
        } else {
            layout = Emulator.getGameEnvironment().getRoomManager().insertCustomLayout(room, map, doorX, doorY, doorRotation);
        }

        if (layout == null) return;

        room.setHasCustomLayout(true);
        room.setNeedsUpdate(true);
        room.setLayout(layout);
        room.setWallSize(wallSize);
        room.setFloorSize(floorSize);
        room.setWallHeight(wallHeight);
        room.save();

        Collection<Habbo> habbos = new ArrayList<>(room.getHabbos());
        Emulator.getGameEnvironment().getRoomManager().unloadRoom(room);
        room = Emulator.getGameEnvironment().getRoomManager().loadRoom(room.getId());

        ServerMessage message = new ForwardToRoomComposer(room.getId()).compose();
        for (Habbo visitor : habbos) {
            visitor.getClient().sendResponse(message);
        }
    }

    private void sendError(String errors) {
        this.client.sendResponse(new BubbleAlertComposer(BubbleAlertKeys.FLOORPLAN_EDITOR_ERROR.key, errors));
    }

    /*
     * Null when RoomLayout.parse will put a tile under the door. The first row sets the width of the
     * layout: a shorter row is filled up to it before it is stored, a longer one gets no tiles at all.
     */
    static String doorError(String[] mapRows, int doorX, int doorY) {
        if (doorX < 0 || doorY < 0 || doorY >= mapRows.length || doorX >= mapRows[doorY].length()) {
            return DOOR_OUTSIDE_MAP;
        }

        if (mapRows[doorY].charAt(doorX) == 'x' || mapRows[doorY].length() > mapRows[0].length()) {
            return DOOR_NOT_ON_TILE;
        }

        return null;
    }

    /* Returns the heightmap to store: the one sent, widened when a furni left in place would end up off the map. */
    private static String settleFurni(Room room, String map, boolean pickUpFurniOfRemovedTiles) {
        FloorPlanChange change = new FloorPlanChange(room.getLayout().getHeightmap(), map);
        List<HabboItem> staying = new ArrayList<>();
        List<int[]> footprints = new ArrayList<>();

        for (HabboItem item : room.getFloorItems()) {
            Rectangle area = RoomLayout.getRectangle(item.getX(), item.getY(),
                    Math.max(1, item.getBaseItem().getWidth()), Math.max(1, item.getBaseItem().getLength()), item.getRotation());

            if (pickUpFurniOfRemovedTiles && change.removesTileUnder(area.x, area.y, area.width, area.height)) {
                room.pickUpItem(item, null);

                if (item.getRoomId() != room.getId()) {
                    /* pickUpItem saves on the thread pool, and the room is about to load its furni from the database again. */
                    item.run();
                    continue;
                }

                /* A plugin cancelled the pick up: the furni is treated like one left in place. */
            }

            staying.add(item);
            footprints.add(new int[]{area.x, area.y, area.width, area.height});
        }

        double[] lifts = change.liftsOf(footprints.toArray(new int[0][]), staying.stream().mapToDouble(HabboItem::getZ).toArray());
        int columns = 0;
        int rows = 0;

        for (int furni = 0; furni < lifts.length; furni++) {
            if (lifts[furni] != 0) {
                /* Room.dispose saves it before the reload. */
                HabboItem item = staying.get(furni);
                item.setZ(item.getZ() + lifts[furni]);
                item.needsUpdate(true);
            }

            int[] footprint = footprints.get(furni);
            columns = Math.max(columns, footprint[0] + footprint[2]);
            rows = Math.max(rows, footprint[1] + footprint[3]);
        }

        return change.heightmapCovering(columns, rows);
    }
}
