package com.myares.olympus.footprint;

import java.util.Set;

/**
 * A furni footprint as tile offsets from its origin tile, flattened to (dx, dy)
 * pairs. Pure arithmetic with no emulator type, so the rules can be tested alone.
 */
final class FootprintShape {
    private FootprintShape() {
    }

    static boolean valid(int[] offsets) {
        return offsets != null && offsets.length >= 2 && offsets.length % 2 == 0;
    }

    static boolean covers(int[] offsets, int originX, int originY, int x, int y) {
        for (int i = 0; i + 1 < offsets.length; i += 2) {
            if (originX + offsets[i] == x && originY + offsets[i + 1] == y) {
                return true;
            }
        }

        return false;
    }

    static void tiles(int[] offsets, int originX, int originY, Set<Long> into) {
        for (int i = 0; i + 1 < offsets.length; i += 2) {
            into.add(key(originX + offsets[i], originY + offsets[i + 1]));
        }
    }

    /** The tiles Room.getItemsAt gives a furni on its own: width by length from the origin. */
    static void rectangle(int originX, int originY, int width, int length, Set<Long> into) {
        for (int x = originX; x < originX + Math.max(1, width); x++) {
            for (int y = originY; y < originY + Math.max(1, length); y++) {
                into.add(key(x, y));
            }
        }
    }

    static long key(int x, int y) {
        return ((long) x << 32) | (y & 0xffffffffL);
    }

    static int x(long key) {
        return (int) (key >> 32);
    }

    static int y(long key) {
        return (int) key;
    }
}
