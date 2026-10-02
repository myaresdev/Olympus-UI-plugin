package com.myares.olympus.rooms.walktile;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.Item;
import com.eu.habbo.habbohotel.items.interactions.InteractionTileWalkMagic;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomLayout;
import com.eu.habbo.habbohotel.rooms.RoomTile;
import com.eu.habbo.habbohotel.rooms.RoomTileState;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.habbohotel.users.inventory.ItemsComponent;
import com.eu.habbo.messages.outgoing.rooms.items.AddFloorItemComposer;
import com.eu.habbo.messages.outgoing.inventory.RemoveHabboItemComposer;
import com.eu.habbo.messages.outgoing.rooms.items.RemoveFloorItemComposer;
import gnu.trove.set.hash.THashSet;

import java.util.ArrayList;

/**
 * One hidden tile_walkmagic item per tile. Arcturus already treats such a tile as OPEN, uses the
 * item Z as stack height and moves avatars at that Z, so a furni raised above it is walked under.
 */
public final class WalkTileManager {
    /* Client -> server: x, y, height * 100 (negative = remove). */
    public static final int BUILDERS_TOOL_WALK_TILE = 4832;
    /* Client -> server: height * 100 for every tile of the room (negative = remove them all). */
    public static final int BUILDERS_TOOL_ROOM_WALK_TILE = 4834;

    public static final double MAX_HEIGHT = 40.0;

    private WalkTileManager() {
    }

    public static boolean isWalkTile(HabboItem item) {
        return item instanceof InteractionTileWalkMagic
                && WalkTileMigration.ITEM_NAME.equals(item.getBaseItem().getName());
    }

    public static void set(Room room, short x, short y, double height, Habbo by) {
        RoomTile tile = room.getLayout() == null ? null : room.getLayout().getTile(x, y);
        if (tile == null) return;

        if (height < 0) {
            remove(room, tile);
            return;
        }

        if (place(room, tile, height)) refresh(room, tile);
    }

    /* Every walkable tile except the door: the door keeps the height the room enters at. */
    public static void setAll(Room room, double height, Habbo by) {
        RoomLayout layout = room.getLayout();
        if (layout == null) return;

        if (height < 0) {
            removeAll(room);
            return;
        }

        THashSet<RoomTile> touched = new THashSet<>();
        for (short x = 0; x < layout.getMapSizeX(); x++) {
            for (short y = 0; y < layout.getMapSizeY(); y++) {
                RoomTile tile = layout.getTile(x, y);
                if (tile == null || tile.state == RoomTileState.INVALID) continue;
                if (tile.x == layout.getDoorX() && tile.y == layout.getDoorY()) continue;

                if (place(room, tile, height)) touched.add(tile);
            }
        }
        refresh(room, touched);
    }

    public static void removeAll(Room room) {
        THashSet<RoomTile> touched = new THashSet<>();
        for (HabboItem item : new ArrayList<>(room.getFloorItems())) {
            if (!isWalkTile(item)) continue;

            RoomTile tile = room.getLayout() == null ? null : room.getLayout().getTile(item.getX(), item.getY());
            if (tile != null) touched.add(tile);
            drop(room, item);
        }
        refresh(room, touched);
    }

    /* Creates or re-heights the tile item and tells the room; the caller refreshes the tile. */
    private static boolean place(Room room, RoomTile tile, double height) {
        height = Math.min(MAX_HEIGHT, Math.round(height * 100.0) / 100.0);

        HabboItem existing = find(room, tile);
        if (existing != null) {
            if (existing.getZ() == height) return false;

            existing.setZ(height);
            existing.needsUpdate(true);
            Emulator.getThreading().run(existing);
            room.updateItem(existing);
            return true;
        }

        Item base = WalkTileMigration.baseItem();
        if (base == null) return false;

        HabboItem item = Emulator.getGameEnvironment().getItemManager()
                .createItem(room.getOwnerId(), base, 0, 0, "");
        if (item == null) return false;

        item.setX(tile.x);
        item.setY(tile.y);
        item.setZ(height);
        item.setRotation(0);
        item.setRoomId(room.getId());
        item.needsUpdate(true);
        room.addHabboItem(item);
        Emulator.getThreading().run(item);
        room.sendComposer(new AddFloorItemComposer(item, room.getFurniOwnerName(item.getUserId())).compose());
        return true;
    }

    public static void remove(Room room, RoomTile tile) {
        HabboItem item = find(room, tile);
        while (item != null) {
            remove(room, item);
            item = find(room, tile);
        }
    }

    /* Also used when the owner picks the room up: the tile never reaches an inventory. */
    public static void remove(Room room, HabboItem item) {
        drop(room, item);

        RoomTile tile = room.getLayout() == null ? null : room.getLayout().getTile(item.getX(), item.getY());
        if (tile != null) refresh(room, tile);
    }

    /*
     * Room.ejectAll/ejectUserFurni hand the whole item set to the inventory even when the per-item
     * pick-up was cancelled, so a bulk pick-up leaves ghost "roomitem.name.99900" entries behind.
     */
    public static void purgeInventory(Habbo habbo) {
        if (habbo == null || habbo.getInventory() == null || habbo.getClient() == null) return;

        ItemsComponent items = habbo.getInventory().getItemsComponent();
        for (HabboItem item : new ArrayList<>(items.getItemsAsValueCollection())) {
            if (!isWalkTile(item)) continue;

            items.removeHabboItem(item);
            habbo.getClient().sendResponse(new RemoveHabboItemComposer(item.getId()));
            Emulator.getGameEnvironment().getItemManager().deleteItem(item);
        }
    }

    private static void drop(Room room, HabboItem item) {
        room.removeHabboItem(item);
        item.setRoomId(0);
        room.sendComposer(new RemoveFloorItemComposer(item).compose());
        Emulator.getGameEnvironment().getItemManager().deleteItem(item);
    }

    private static HabboItem find(Room room, RoomTile tile) {
        for (HabboItem item : room.getItemsAt(tile)) {
            if (isWalkTile(item)) return item;
        }
        return null;
    }

    private static void refresh(Room room, RoomTile tile) {
        THashSet<RoomTile> tiles = new THashSet<>();
        tiles.add(tile);
        refresh(room, tiles);
    }

    private static void refresh(Room room, THashSet<RoomTile> tiles) {
        if (tiles.isEmpty()) return;

        room.updateTiles(tiles);
        for (RoomTile tile : tiles) {
            room.updateHabbosAt(tile.x, tile.y);
            room.updateBotsAt(tile.x, tile.y);
        }
    }
}
