/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.mapping;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import com.myares.olympus.snowwar.SnowWarPoint;

/**
 * Parsed SnowWar arena (README 5.4).
 */
public class SnowWarMap {

    private static final int[][] STRAIGHT_STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final int mapId;
    private final List<String> heightmapRows;
    private final List<SnowWarItem> items;
    private final List<SnowWarPoint> machinePositions;

    private final int sizeX;
    private final int sizeY;
    private final SnowWarTile[][] tiles;
    private final boolean[][] playArea;

    public SnowWarMap(
            int mapId,
            List<String> heightmapRows,
            List<SnowWarItem> items,
            List<SnowWarPoint> machinePositions) {
        this.mapId = mapId;
        this.heightmapRows = heightmapRows;
        this.items = items;
        this.machinePositions = machinePositions;

        this.sizeY = heightmapRows.size();
        this.sizeX = heightmapRows.isEmpty() ? 0 : heightmapRows.get(0).length();
        this.tiles = new SnowWarTile[this.sizeX][this.sizeY];

        for (int y = 0; y < this.sizeY; y++) {
            String row = heightmapRows.get(y);

            for (int x = 0; x < this.sizeX; x++) {
                char tileChar = x < row.length() ? row.charAt(x) : 'x';
                boolean blocked = tileChar == 'X' || tileChar == 'x';

                List<SnowWarItem> itemsAtPosition = new ArrayList<>();
                for (SnowWarItem item : items) {
                    // A furni occupies its whole footprint (width x length,
                    // extending +x/+y from its origin tile, swapped for the
                    // 90/270 rotations) - not just the origin tile - so a 3x3
                    // prop blocks all nine tiles it covers, matching the room
                    // engine. Single-tile props keep their old behaviour.
                    int effW = item.getEffectiveWidth();
                    int effL = item.getEffectiveLength();
                    if (x >= item.getX() && x < item.getX() + effW && y >= item.getY() && y < item.getY() + effL) {
                        itemsAtPosition.add(item);
                    }
                }

                this.tiles[x][y] = new SnowWarTile(x, y, blocked, itemsAtPosition);
            }
        }

        this.playArea = this.largestWalkableArea();
    }

    /**
     * The biggest stretch of tiles a player can walk across. A room model keeps
     * its door as a lone walkable tile outside the arena (0,22 in Dragon Cave
     * and Fight Night): whoever started there could never reach the game.
     */
    private boolean[][] largestWalkableArea() {
        boolean[][] largest = new boolean[this.sizeX][this.sizeY];
        int largestSize = 0;
        boolean[][] visited = new boolean[this.sizeX][this.sizeY];

        for (int startY = 0; startY < this.sizeY; startY++) {
            for (int startX = 0; startX < this.sizeX; startX++) {
                if (visited[startX][startY] || !this.tiles[startX][startY].isWalkable()) {
                    continue;
                }

                boolean[][] area = new boolean[this.sizeX][this.sizeY];
                int size = 0;
                ArrayDeque<int[]> open = new ArrayDeque<>();
                visited[startX][startY] = true;
                open.add(new int[] {startX, startY});

                while (!open.isEmpty()) {
                    int[] tile = open.poll();
                    area[tile[0]][tile[1]] = true;
                    size++;

                    for (int[] step : STRAIGHT_STEPS) {
                        int x = tile[0] + step[0];
                        int y = tile[1] + step[1];
                        if (x < 0 || y < 0 || x >= this.sizeX || y >= this.sizeY) {
                            continue;
                        }
                        if (visited[x][y] || !this.tiles[x][y].isWalkable()) {
                            continue;
                        }
                        visited[x][y] = true;
                        open.add(new int[] {x, y});
                    }
                }

                if (size > largestSize) {
                    largest = area;
                    largestSize = size;
                }
            }
        }
        return largest;
    }

    public int getMapId() {
        return this.mapId;
    }

    public int getSizeX() {
        return this.sizeX;
    }

    public int getSizeY() {
        return this.sizeY;
    }

    public SnowWarTile getTile(int x, int y) {
        if (x < 0 || y < 0 || x >= this.sizeX || y >= this.sizeY) {
            return null;
        }
        return this.tiles[x][y];
    }

    public SnowWarTile getTile(SnowWarPoint position) {
        return this.getTile(position.getX(), position.getY());
    }

    public List<SnowWarItem> getItems() {
        return this.items;
    }

    /**
     * Items serialized in the LevelData packet (machine tiles are excluded,
     * machines have their own section).
     */
    public List<SnowWarItem> getVisibleItems() {
        List<SnowWarItem> visible = new ArrayList<>();
        for (SnowWarItem item : this.items) {
            if (!item.isHidden()) {
                visible.add(item);
            }
        }
        return visible;
    }

    public List<SnowWarPoint> getMachinePositions() {
        return this.machinePositions;
    }

    /**
     * Heightmap in wire format: rows separated by (char) 13.
     */
    public String getHeightmapForPacket() {
        return String.join(String.valueOf((char) 13), this.heightmapRows);
    }

    /**
     * Random spawn tile, spread out from already-assigned spawns: starts by
     * demanding a generous distance between players and relaxes the
     * requirement until candidates exist. Runs before the deterministic tick
     * loop starts and the resulting positions are transmitted in the full
     * game status, so server-side randomness is safe here.
     */
    public SnowWarPoint generateSpawn(Collection<SnowWarPoint> occupied, Random random) {
        for (int minDistance = 12; minDistance >= 0; minDistance -= 2) {
            int minDistanceSquared = minDistance * minDistance;
            List<SnowWarPoint> candidates = new ArrayList<>();

            for (int y = 0; y < this.sizeY; y++) {
                for (int x = 0; x < this.sizeX; x++) {
                    if (!this.playArea[x][y]) {
                        continue;
                    }

                    SnowWarPoint candidate = new SnowWarPoint(x, y);
                    boolean valid = true;
                    for (SnowWarPoint used : occupied) {
                        if (candidate.getDistanceSquared(used) < Math.max(1, minDistanceSquared)) {
                            valid = false;
                            break;
                        }
                    }

                    if (valid) {
                        candidates.add(candidate);
                    }
                }
            }

            if (!candidates.isEmpty()) {
                return candidates.get(random.nextInt(candidates.size()));
            }
        }

        return new SnowWarPoint(0, 0);
    }
}
