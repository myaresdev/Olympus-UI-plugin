package com.myares.olympus.footprint;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomLayout;
import com.eu.habbo.habbohotel.rooms.RoomTile;
import com.eu.habbo.habbohotel.rooms.RoomTileState;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.plugin.events.furniture.FurnitureMovedEvent;
import com.eu.habbo.plugin.events.furniture.FurniturePlacedEvent;
import gnu.trove.set.hash.THashSet;
import org.apache.commons.math3.util.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lets a furni occupy tiles that are not a rectangle, without touching the
 * emulator: the furni declares them (see Footprints) and every room gets a
 * FootprintTileCache in place of its tile cache.
 *
 * What the emulator still decides from its own rectangle, because it does the
 * arithmetic inline and never asks a furni: which tiles it refreshes on a move
 * or a pick-up (made good at the next room cycle, within half a second) and the
 * fit check of a furni moved by hand, repeated here on the declared tiles.
 */
public final class FootprintHook {
    private static final Logger LOGGER = LoggerFactory.getLogger(FootprintHook.class);
    private static final Object LOCK = new Object();
    private static final AtomicBoolean REPORTED = new AtomicBoolean();
    private static final AtomicBoolean REFUSED = new AtomicBoolean();

    private static volatile Field tileCache;

    private FootprintHook() {
    }

    /** Rooms that were loaded before the plugin was enabled. */
    public static void installInLoadedRooms() {
        for (Room room : Emulator.getGameEnvironment().getRoomManager().getActiveRooms()) {
            if (room.isLoaded()) {
                onRoomLoaded(room);
            }
        }
    }

    /* The tile states of a loading room come from the stock rectangle: recompute those a declared footprint changes. */
    public static void onRoomLoaded(Room room) {
        FootprintTileCache cache = install(room);
        if (cache == null) {
            return;
        }

        try {
            cache.scan();
            cache.reconcile();
        } catch (RuntimeException e) {
            LOGGER.error("Olympus UI -> footprint: room {} not scanned", room.getId(), e);
        }
    }

    /* Fires before the furni joins the room: tracked from now, its tiles are right on the first refresh. */
    public static void onFurniturePlaced(FurniturePlacedEvent event) {
        if (event.furniture == null || event.location == null || !Footprints.declares(event.furniture.getClass())) {
            return;
        }

        Room room = event.habbo == null ? null : event.habbo.getHabboInfo().getCurrentRoom();
        FootprintTileCache cache = room == null ? null : install(room);
        if (cache != null) {
            cache.track(event.furniture);
        }
    }

    /*
     * Room.moveFurniTo checks the origin tile alone when the rotation is not one
     * of its four. The event carries the new tile but not the new rotation, so
     * the check covers a move that keeps the rotation, which is what a drag is.
     */
    public static void onFurnitureMoved(FurnitureMovedEvent event) {
        HabboItem furni = event.furniture;

        if (event.isCancelled() || event.hasPluginHelper() || furni == null || event.newPosition == null
                || event.newPosition.equals(event.oldPosition)) {
            return;
        }

        int[] offsets = Footprints.declared(furni, furni.getRotation());
        if (offsets == null) {
            return;
        }

        Room room = Emulator.getGameEnvironment().getRoomManager().getRoom(furni.getRoomId());
        if (room != null && !fits(room, furni, event.newPosition, offsets)) {
            event.setCancelled(true);
        }
    }

    /* Room.furnitureFitsAt, on the declared tiles instead of the rectangle. */
    static boolean fits(Room room, HabboItem furni, RoomTile origin, int[] offsets) {
        RoomLayout layout = room.getLayout();
        if (layout == null) {
            return false;
        }

        boolean unitsBlock = !Emulator.getConfig().getBoolean("wired.place.under", false)
                || (!furni.isWalkable() && !furni.getBaseItem().allowSit() && !furni.getBaseItem().allowLay());
        List<Pair<RoomTile, THashSet<HabboItem>>> under = new ArrayList<>();

        for (int i = 0; i + 1 < offsets.length; i += 2) {
            RoomTile tile = layout.getTile((short) (origin.x + offsets[i]), (short) (origin.y + offsets[i + 1]));

            if (tile == null || tile.getState() == RoomTileState.INVALID) {
                return false;
            }

            if (unitsBlock && (room.hasHabbosAt(tile.x, tile.y) || room.hasBotsAt(tile.x, tile.y) || room.hasPetsAt(tile.x, tile.y))) {
                return false;
            }

            HabboItem top = room.getTopItemAt(tile.x, tile.y, furni);
            if (top != null && !top.getBaseItem().allowStack() && !tile.getAllowStack()) {
                return false;
            }

            under.add(Pair.create(tile, room.getItemsAt(tile)));
        }

        return furni.canStackAt(room, under);
    }

    static void write(Field field, Object target, Object value) throws IllegalAccessException {
        field.setAccessible(true);
        field.set(target, value);
    }

    /*
     * Room.tileCache is a public final field with no setter. Writing it through
     * reflection is allowed for an instance field once setAccessible succeeds;
     * if a future JDK refuses, the rooms keep the stock cache and rectangle.
     */
    static FootprintTileCache install(Room room) {
        if (room == null) {
            return null;
        }

        synchronized (LOCK) {
            if (room.tileCache instanceof FootprintTileCache) {
                return (FootprintTileCache) room.tileCache;
            }

            try {
                Field field = tileCache;
                if (field == null) {
                    field = Room.class.getField("tileCache");
                    tileCache = field;
                }

                FootprintTileCache cache = new FootprintTileCache(room);
                write(field, room, cache);

                if (room.tileCache != cache) {
                    throw new IllegalStateException("Room.tileCache kept its old value");
                }

                if (REPORTED.compareAndSet(false, true)) {
                    LOGGER.info("Olympus UI -> footprint: furni may declare {}(int rotation), tile cache replaced per room", Footprints.METHOD);
                }

                return cache;
            } catch (Exception | LinkageError e) {
                if (REFUSED.compareAndSet(false, true)) {
                    LOGGER.error("Olympus UI -> footprint: Room.tileCache cannot be replaced, declared footprints are ignored", e);
                }

                return null;
            }
        }
    }
}
