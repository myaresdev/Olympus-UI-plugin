package com.myares.olympus.snowwar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;
import com.myares.olympus.snowwar.mapping.SnowWarItemProperties;
import com.myares.olympus.snowwar.mapping.SnowWarMap;

public class SnowWarArcticIslandFixtureTest {

    @Test
    public void bundlesTheGameCenterArcticIslandHeightmapAndFurniture() throws IOException {
        String heightmap = readResource("/snowwar/arena_8_heightmap.txt");
        String items = readResource("/snowwar/arena_8.dat");

        assertEquals(50, heightmap.lines().count());
        assertEquals(50, heightmap.lines().findFirst().orElseThrow().length());
        assertEquals(101, items.lines().count());
        assertTrue(items.contains("snst_tree1 19 41 0"));
        assertTrue(items.contains("snst_fence 17 14 2"));
        assertTrue(items.contains("ads_igorraygun 28 12 4"));
        assertTrue(SnowWarItemProperties.isKnownItem("snst_block1"));
        assertTrue(SnowWarItemProperties.isKnownItem("snst_tree1"));
        assertTrue(SnowWarItemProperties.isKnownItem("snst_fence"));
    }

    @Test
    public void bundlesEveryOriginalSelectableArena() throws IOException {
        List<Integer> arenaIds = SnowWarArenaRepository.OFFICIAL_ARENAS.stream().map(SnowWarArenaDefinition::id).toList();
        assertEquals(List.of(8, 9, 11), arenaIds);

        for (Integer arenaId : arenaIds) {
            String heightmap = readResource("/snowwar/arena_" + arenaId + "_heightmap.txt");
            String items = readResource("/snowwar/arena_" + arenaId + ".dat");
            assertEquals(50, heightmap.lines().count());
            assertTrue(items.lines().count() > 30);
        }
    }

    /**
     * The AIR Arctic Island pond (room_models 'snowstorm_arena_1', from
     * Domexx/GameCenter) is a frozen moat, three tiles wide, around a walkable
     * snow island, crossed by a one-tile plank on every side. The painted
     * snst_bg_1_a_big backdrop shows exactly this ring and these planks.
     */
    @Test
    public void arcticIslandPondIsAMoatAroundAWalkableIslandWithFourPlanks() throws IOException {
        List<String> rows =
                readResource("/snowwar/arena_8_heightmap.txt").lines().toList();

        assertEquals(
                "a custom arena starts from the Arctic Island floor",
                readResource("/snowwar/model_arena_1_heightmap.txt").lines().toList(),
                rows);

        for (int y = 19; y <= 30; y++) {
            for (int x = 20; x <= 32; x++) {
                boolean island = x >= 23 && x <= 29 && y >= 22 && y <= 27;
                boolean northPlank = x == 25 && y >= 19 && y <= 21;
                boolean eastPlank = y == 24 && x >= 30 && x <= 32;
                boolean westPlank = y == 26 && x >= 20 && x <= 22;
                boolean southPlank = x == 27 && y >= 28 && y <= 30;
                char expected = island || northPlank || eastPlank || westPlank || southPlank ? '0' : 'x';
                assertEquals("tile " + x + "," + y, expected, rows.get(y).charAt(x));
            }
        }

        SnowWarMap map = new SnowWarMap(8, rows, List.of(), List.of());
        assertFalse(map.getTile(20, 19).isWalkable());
        assertFalse(map.getTile(24, 20).isWalkable());
        assertFalse(map.getTile(31, 29).isWalkable());
        assertTrue("island", map.getTile(26, 24).isWalkable());
        assertTrue("north plank", map.getTile(25, 20).isWalkable());
        assertTrue("east plank", map.getTile(31, 24).isWalkable());
        assertTrue("west plank", map.getTile(21, 26).isWalkable());
        assertTrue("south plank", map.getTile(27, 29).isWalkable());
    }

    /** Like the original, a snowball machine stands in the middle of the island. */
    @Test
    public void arcticIslandHasASnowballMachineInTheMiddleOfTheIsland() throws IOException {
        List<String> rows =
                readResource("/snowwar/arena_8_heightmap.txt").lines().toList();
        List<String> machines =
                readResource("/snowwar/arena_8_snowmachines.dat").lines().toList();

        assertEquals("island machine only", List.of("25 24"), machines);
        for (String machine : machines) {
            String[] parts = machine.trim().split("\\s+");
            int x = Integer.parseInt(parts[0]);
            int y = Integer.parseInt(parts[1]);
            // A machine covers x..x+2 on its row and is used from (x, y + 1).
            for (int dx = 0; dx < 3; dx++) {
                assertEquals("machine tile " + (x + dx) + "," + y, '0', rows.get(y).charAt(x + dx));
            }
            assertEquals("pickup tile " + x + "," + (y + 1), '0', rows.get(y + 1).charAt(x));
        }
    }

    private static String readResource(String name) throws IOException {
        try (java.io.InputStream stream = SnowWarArcticIslandFixtureTest.class.getResourceAsStream(name)) {
            if (stream == null) {
                throw new IOException("Missing resource " + name);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).strip();
        }
    }
}
