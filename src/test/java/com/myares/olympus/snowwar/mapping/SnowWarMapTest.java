package com.myares.olympus.snowwar.mapping;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import com.myares.olympus.snowwar.SnowWarPoint;

public class SnowWarMapTest {

    @Test
    public void nobodySpawnsOnAWalkableTileCutOffFromTheArena() {
        SnowWarMap map = new SnowWarMap(1, List.of("0xx00", "xxx00", "xxx00"), List.of(), List.of());
        Random random = new Random(7);

        for (int i = 0; i < 500; i++) {
            SnowWarPoint spawn = map.generateSpawn(List.of(), random);
            assertTrue("spawn " + spawn.getX() + "," + spawn.getY(), spawn.getX() >= 3);
        }
    }

    /** Dragon Cave and Fight Night carry the door of their room model at 0,22. */
    @Test
    public void theBundledArenasNeverSpawnOnTheirDoorTile() throws IOException {
        for (int arenaId : new int[] {9, 11}) {
            List<String> rows = readRows("/snowwar/arena_" + arenaId + "_heightmap.txt");
            assertEquals("arena " + arenaId + " door", '0', rows.get(22).charAt(0));

            SnowWarMap map = new SnowWarMap(arenaId, rows, List.of(), List.of());
            Random random = new Random(arenaId);
            for (int i = 0; i < 20000; i++) {
                assertNotEquals("arena " + arenaId, new SnowWarPoint(0, 22), map.generateSpawn(List.of(), random));
            }
        }
    }

    private static List<String> readRows(String name) throws IOException {
        try (InputStream stream = SnowWarMapTest.class.getResourceAsStream(name)) {
            if (stream == null) {
                throw new IOException("Missing resource " + name);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).strip().lines().toList();
        }
    }
}
