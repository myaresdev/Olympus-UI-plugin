package com.myares.olympus.footprint;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomLayout;
import com.eu.habbo.habbohotel.rooms.RoomTile;
import com.eu.habbo.habbohotel.users.HabboItem;
import gnu.trove.set.hash.THashSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stands in for Room.tileCache, the only point every "which furni are on this
 * tile" question goes through: Room.getItemsAt reads it first and stores its
 * own rectangle scan in it.
 *
 * A room without a furni that declares a footprint behaves as a plain map. With
 * one, the scan result is corrected on its way in, and the room cycle, which
 * clears the cache twice a second, is the moment the moved footprints get their
 * tiles recomputed.
 */
final class FootprintTileCache extends ConcurrentHashMap<RoomTile, THashSet<HabboItem>> {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = LoggerFactory.getLogger(FootprintTileCache.class);

    /* Set while get() asks the room for the full scan, so the nested lookup misses. */
    private static final ThreadLocal<Boolean> SCANNING = new ThreadLocal<>();

    private final transient Room room;
    private final transient FootprintLedger<HabboItem> ledger;

    FootprintTileCache(final Room room) {
        this.room = room;
        this.ledger = new FootprintLedger<>(new FootprintLedger.Probe<HabboItem>() {
            @Override
            public boolean present(HabboItem furni) {
                return furni.getRoomId() == room.getId() && room.getHabboItem(furni.getId()) == furni;
            }

            @Override
            public int x(HabboItem furni) {
                return furni.getX();
            }

            @Override
            public int y(HabboItem furni) {
                return furni.getY();
            }

            @Override
            public int rotation(HabboItem furni) {
                return furni.getRotation();
            }

            @Override
            public int[] offsets(HabboItem furni, int rotation) {
                return Footprints.declared(furni, rotation);
            }

            /* Same rule as Room.getItemsAt: only rotations 2 and 6 swap the sides. */
            @Override
            public void stockTiles(HabboItem furni, Set<Long> into) {
                boolean turned = furni.getRotation() == 2 || furni.getRotation() == 6;
                int width = furni.getBaseItem().getWidth();
                int length = furni.getBaseItem().getLength();

                FootprintShape.rectangle(furni.getX(), furni.getY(), turned ? length : width, turned ? width : length, into);
            }
        });
    }

    /*
     * Room.getItemsAt(tile, true) returns at the first furni its rectangle test
     * finds and stores nothing. With a declared footprint in the room that
     * answer can be wrong both ways, so a miss is answered with the full scan,
     * which comes back through put() below.
     */
    @Override
    public THashSet<HabboItem> get(Object key) {
        THashSet<HabboItem> cached = super.get(key);

        if (cached != null || this.ledger.isEmpty() || SCANNING.get() != null || !(key instanceof RoomTile)) {
            return cached;
        }

        SCANNING.set(Boolean.TRUE);
        try {
            return this.room.getItemsAt((RoomTile) key, false);
        } finally {
            SCANNING.remove();
        }
    }

    /* Room.getItemsAt returns the very set it stores, so correcting it here corrects its answer. */
    @Override
    public THashSet<HabboItem> put(RoomTile tile, THashSet<HabboItem> found) {
        for (HabboItem furni : found) {
            if (Footprints.declares(furni.getClass())) {
                this.ledger.track(furni);
            }
        }

        if (!this.ledger.isEmpty()) {
            this.ledger.correct(found, tile.x, tile.y);
        }

        return super.put(tile, found);
    }

    @Override
    public void clear() {
        super.clear();

        try {
            this.reconcile();
        } catch (RuntimeException e) {
            LOGGER.error("Olympus UI -> footprint: room {} tiles not refreshed", this.room.getId(), e);
        }
    }

    void track(HabboItem furni) {
        if (furni != null && Footprints.declares(furni.getClass())) {
            this.ledger.track(furni);
        }
    }

    /* The room loads with the cache switched off: nothing in it went through put(). */
    void scan() {
        for (HabboItem furni : this.room.getFloorItems()) {
            this.track(furni);
        }
    }

    /* Recomputes the tiles a declared footprint entered or left since the last call. */
    void reconcile() {
        if (this.ledger.isEmpty() || !this.room.isLoaded()) {
            return;
        }

        RoomLayout layout = this.room.getLayout();
        if (layout == null) {
            return;
        }

        THashSet<RoomTile> tiles = new THashSet<>();
        for (long key : this.ledger.reconcile()) {
            RoomTile tile = layout.getTile((short) FootprintShape.x(key), (short) FootprintShape.y(key));
            if (tile != null) {
                tiles.add(tile);
            }
        }

        if (tiles.isEmpty()) {
            return;
        }

        this.room.updateTiles(tiles);

        for (RoomTile tile : tiles) {
            this.room.updateHabbosAt(tile.x, tile.y);
            this.room.updateBotsAt(tile.x, tile.y);
        }
    }
}
