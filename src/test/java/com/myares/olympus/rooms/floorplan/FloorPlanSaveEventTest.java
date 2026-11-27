package com.myares.olympus.rooms.floorplan;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class FloorPlanSaveEventTest {
    private static String doorError(String map, int doorX, int doorY) {
        return FloorPlanSaveEvent.doorError(map.split("\r"), doorX, doorY);
    }

    @Test
    public void aDoorOnATileIsAccepted() {
        assertNull(doorError("x00\r000", 0, 1));
    }

    @Test
    public void aDoorOffTheMapIsRefused() {
        assertEquals(FloorPlanSaveEvent.DOOR_OUTSIDE_MAP, doorError("00\r00", 2, 0));
        assertEquals(FloorPlanSaveEvent.DOOR_OUTSIDE_MAP, doorError("00\r00", 0, 2));
        assertEquals(FloorPlanSaveEvent.DOOR_OUTSIDE_MAP, doorError("00\r00", -1, 0));
    }

    @Test
    public void aDoorOnAVoidTileIsRefused() {
        assertEquals(FloorPlanSaveEvent.DOOR_NOT_ON_TILE, doorError("x00\r000", 0, 0));
    }

    /* With the map checks switched off the rows can differ: the layout gives no tile to a row longer than the first. */
    @Test
    public void aDoorOnARowLongerThanTheFirstIsRefused() {
        assertEquals(FloorPlanSaveEvent.DOOR_NOT_ON_TILE, doorError("00\r0000", 1, 1));
    }

    @Test
    public void aDoorOnARowShorterThanTheFirstIsAccepted() {
        assertNull(doorError("0000\r00", 1, 1));
    }
}
