package com.myares.olympus.footprint;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The furni of one room that declare a footprint, and where each was last seen.
 *
 * Two jobs. correct() fixes the list of furni the emulator found on a tile, from
 * the furni's live position. reconcile() compares that position with the last
 * one seen and names the tiles whose state has to be recomputed, because the
 * emulator only refreshes the tiles of its own rectangle.
 *
 * Generic over the furni type and fed through a Probe, so it runs in a test
 * without an emulator.
 */
final class FootprintLedger<T> {
    interface Probe<T> {
        /** Still a floor furni of this room. */
        boolean present(T furni);

        int x(T furni);

        int y(T furni);

        int rotation(T furni);

        /** Declared offsets for the rotation, or null when the stock rectangle applies. */
        int[] offsets(T furni, int rotation);

        /** The tiles the emulator gives the furni on its own, where it stands now. */
        void stockTiles(T furni, Set<Long> into);
    }

    /* A furni is tracked from FurniturePlacedEvent, which fires before it joins the room. */
    static final int GONE_AFTER = 2;

    private final Probe<T> probe;
    private final Map<T, Sighting> sightings = new ConcurrentHashMap<>();

    FootprintLedger(Probe<T> probe) {
        this.probe = probe;
    }

    boolean isEmpty() {
        return this.sightings.isEmpty();
    }

    int size() {
        return this.sightings.size();
    }

    boolean tracks(T furni) {
        return this.sightings.containsKey(furni);
    }

    void track(T furni) {
        this.sightings.putIfAbsent(furni, new Sighting());
    }

    /** Makes the furni found on tile (x, y) agree with the declared footprints. */
    void correct(Collection<T> found, int x, int y) {
        for (T furni : this.sightings.keySet()) {
            if (!this.probe.present(furni)) {
                continue;
            }

            int[] offsets = this.probe.offsets(furni, this.probe.rotation(furni));
            if (offsets == null) {
                continue;
            }

            if (FootprintShape.covers(offsets, this.probe.x(furni), this.probe.y(furni), x, y)) {
                found.add(furni);
            } else {
                found.remove(furni);
            }
        }
    }

    /** The tiles to recompute since the last call, as FootprintShape keys. */
    synchronized Set<Long> reconcile() {
        Set<Long> stale = new HashSet<>();

        for (Iterator<Map.Entry<T, Sighting>> it = this.sightings.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<T, Sighting> entry = it.next();
            T furni = entry.getKey();
            Sighting last = entry.getValue();

            if (!this.probe.present(furni)) {
                if (last.offsets != null) {
                    FootprintShape.tiles(last.offsets, last.x, last.y, stale);
                    last.offsets = null;
                }

                if (++last.misses >= GONE_AFTER) {
                    it.remove();
                }

                continue;
            }

            int x = this.probe.x(furni);
            int y = this.probe.y(furni);
            int rotation = this.probe.rotation(furni);
            int[] offsets = this.probe.offsets(furni, rotation);
            boolean moved = !last.seen || last.x != x || last.y != y || last.rotation != rotation;

            if ((moved || !Arrays.equals(last.offsets, offsets)) && (last.offsets != null || offsets != null)) {
                if (last.offsets != null) {
                    FootprintShape.tiles(last.offsets, last.x, last.y, stale);
                }

                if (offsets != null) {
                    FootprintShape.tiles(offsets, x, y, stale);
                }

                this.probe.stockTiles(furni, stale);
            }

            last.seen = true;
            last.misses = 0;
            last.x = x;
            last.y = y;
            last.rotation = rotation;
            last.offsets = offsets;
        }

        return stale;
    }

    private static final class Sighting {
        boolean seen;
        int misses;
        int x;
        int y;
        int rotation;
        int[] offsets;
    }
}
