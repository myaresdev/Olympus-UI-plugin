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
}
