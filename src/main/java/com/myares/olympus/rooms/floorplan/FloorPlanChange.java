package com.myares.olympus.rooms.floorplan;

import java.util.Arrays;

/**
 * What a saved floor plan does to the furni already standing in the room.
 * Heightmaps are the emulator's: rows split by \r, 'x' for no tile, 0-9 then
 * a-z for the height. A furni is given as the footprint it covers as placed,
 * rotation already applied.
 */
public final class FloorPlanChange {
    private static final int NO_TILE = -1;
    private static final double NOTHING_UNDER = Double.NEGATIVE_INFINITY;

    private final String[] before;
    private final String[] after;

    public FloorPlanChange(String heightmapBefore, String heightmapAfter) {
        this.before = rows(heightmapBefore);
        this.after = rows(heightmapAfter);
    }

    public boolean removesTileUnder(int x, int y, int width, int length) {
        for (int tileY = y; tileY < y + length; tileY++) {
            for (int tileX = x; tileX < x + width; tileX++) {
                if (heightAt(this.before, tileX, tileY) != NO_TILE && heightAt(this.after, tileX, tileY) == NO_TILE) return true;
            }
        }

        return false;
    }

    /*
     * How far each furni moves, footprints given as {x, y, width, length}. A furni rests on the
     * highest thing under it, a tile or another furni, and moves as much as that does, so what
     * stands on a table goes with the table. One that lost a tile is left exactly where it was.
     */
    public double[] liftsOf(int[][] footprints, double[] heights) {
        Integer[] lowestFirst = new Integer[footprints.length];
        for (int furni = 0; furni < lowestFirst.length; furni++) lowestFirst[furni] = furni;

        /* At the same height the wider one goes first: it is the rug or the table, not what stands on it. */
        Arrays.sort(lowestFirst, (one, other) -> heights[one] != heights[other]
                ? Double.compare(heights[one], heights[other])
                : Integer.compare(area(footprints[other]), area(footprints[one])));

        double[] lifts = new double[footprints.length];

        for (int position = 0; position < lowestFirst.length; position++) {
            int furni = lowestFirst[position];
            int[] footprint = footprints[furni];

            if (removesTileUnder(footprint[0], footprint[1], footprint[2], footprint[3])) continue;

            double from = floorUnder(this.before, footprint);
            double to = floorUnder(this.after, footprint);

            for (int below = 0; below < position; below++) {
                int support = lowestFirst[below];
                if (!overlap(footprint, footprints[support])) continue;

                from = Math.max(from, heights[support]);
                to = Math.max(to, heights[support] + lifts[support]);
            }

            if (from != NOTHING_UNDER && to != NOTHING_UNDER) lifts[furni] = to - from;
        }

        return lifts;
    }

    /*
     * RoomLayout.getTile is null outside the map and the emulator dereferences the
     * tile of a furni without checking, so a plan that got narrower or shorter
     * is widened again with void tiles up to the furni left in place. Never past
     * the old size: a furni that was already off the map stays the emulator's problem.
     */
    public String heightmapCovering(int columns, int rowCount) {
        int width = Math.max(width(this.after), Math.min(columns, width(this.before)));
        int length = Math.max(this.after.length, Math.min(rowCount, this.before.length));
        StringBuilder map = new StringBuilder(length * (width + 1));

        for (int y = 0; y < length; y++) {
            if (y > 0) map.append('\r');

            String row = y < this.after.length ? this.after[y] : "";
            map.append(row);
            for (int x = row.length(); x < width; x++) map.append('x');
        }

        return map.toString();
    }

    private static String[] rows(String heightmap) {
        return heightmap == null ? new String[0] : heightmap.replace("\n", "").split("\r");
    }

    private static int width(String[] rows) {
        return rows.length == 0 ? 0 : rows[0].length();
    }

    private static int area(int[] footprint) {
        return footprint[2] * footprint[3];
    }

    private static boolean overlap(int[] one, int[] other) {
        return one[0] < other[0] + other[2] && other[0] < one[0] + one[2] && one[1] < other[1] + other[3] && other[1] < one[1] + one[3];
    }

    private static double floorUnder(String[] rows, int[] footprint) {
        int highest = NO_TILE;

        for (int tileY = footprint[1]; tileY < footprint[1] + footprint[3]; tileY++) {
            for (int tileX = footprint[0]; tileX < footprint[0] + footprint[2]; tileX++) {
                highest = Math.max(highest, heightAt(rows, tileX, tileY));
            }
        }

        return highest == NO_TILE ? NOTHING_UNDER : highest;
    }

    private static int heightAt(String[] rows, int x, int y) {
        if (y < 0 || y >= rows.length || x < 0 || x >= rows[y].length()) return NO_TILE;

        char square = Character.toLowerCase(rows[y].charAt(x));
        if (square == 'x') return NO_TILE;
        if (square >= '0' && square <= '9') return square - '0';
        if (square >= 'a' && square <= 'z') return 10 + (square - 'a');

        return 0;
    }
}
