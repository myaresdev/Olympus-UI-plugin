package com.myares.olympus.snowwar.mapping;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import com.myares.olympus.snowwar.SnowWarPoint;

public class SnowWarMapsManagerTest {

    @Test
    public void recognizesBothEditorAndAirMachineClassnames() {
        assertTrue(SnowWarMapsManager.isMachineName("snowball_machine"));
        assertTrue(SnowWarMapsManager.isMachineName("s_snowball_machine"));
        assertFalse(SnowWarMapsManager.isMachineName("snst_block1"));
    }

    @Test
    public void preservesOfficialMachineAndPileOnlyLayouts() {
        List<SnowWarPoint> arcticMachines = new ArrayList<>();
        assertTrue(SnowWarMapsManager.loadBundledMachines(8, new ArrayList<>(), arcticMachines));
        // Arctic Island has a single machine, in the middle of the island.
        assertEquals(List.of(new SnowWarPoint(25, 24)), arcticMachines);

        for (int mapId : List.of(9, 11)) {
            List<SnowWarPoint> machines = new ArrayList<>();
            assertTrue(SnowWarMapsManager.loadBundledMachines(mapId, new ArrayList<>(), machines));
            assertTrue(machines.isEmpty());
        }
    }

    @Test
    public void aMalformedLayoutLineIsSkippedAndTheRestIsRead() {
        List<SnowWarItem> items = new ArrayList<>();
        List<SnowWarPoint> machines = new ArrayList<>();

        SnowWarMapsManager.readLayout(
                1000,
                String.join(
                        "\r\n",
                        "snst_tree1 4 5 0 3 2300 0",
                        "snst_block1 x 5 0 3 2300",
                        "snowball_machine 26 -",
                        "snst_fence 6 7 2 3 99999999999",
                        "spawn 25 12 1 1"),
                items,
                machines);

        assertEquals(1, items.size());
        assertTrue(machines.isEmpty());
    }

    @Test
    public void aMissingLayoutLeavesTheListsEmpty() {
        List<SnowWarItem> items = new ArrayList<>();

        SnowWarMapsManager.readLayout(1000, null, items, new ArrayList<>());

        assertTrue(items.isEmpty());
    }
}
