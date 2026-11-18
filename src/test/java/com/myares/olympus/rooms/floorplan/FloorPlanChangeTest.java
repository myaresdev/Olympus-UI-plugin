package com.myares.olympus.rooms.floorplan;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FloorPlanChangeTest {
    private static double lift(FloorPlanChange change, int x, int y, int width, int length) {
        return change.liftsOf(new int[][]{{x, y, width, length}}, new double[]{0})[0];
    }

    @Test
    public void aFurniFollowsItsTileUpAndDown() {
        FloorPlanChange change = new FloorPlanChange("00\r25", "30\r20");

        assertEquals(3, lift(change, 0, 0, 1, 1), 0);
        assertEquals(0, lift(change, 1, 0, 1, 1), 0);
        assertEquals(0, lift(change, 0, 1, 1, 1), 0);
        assertEquals(-5, lift(change, 1, 1, 1, 1), 0);
    }

    @Test
    public void heightsPastNineAreLetters() {
        FloorPlanChange change = new FloorPlanChange("9", "C");

        assertEquals(3, lift(change, 0, 0, 1, 1), 0);
    }

    @Test
    public void aWideFurniFollowsTheHighestTileUnderIt() {
        assertEquals(2, lift(new FloorPlanChange("00", "02"), 0, 0, 2, 1), 0);
        assertEquals(0, lift(new FloorPlanChange("11", "10"), 0, 0, 2, 1), 0);
        assertEquals(-1, lift(new FloorPlanChange("01", "00"), 0, 0, 2, 1), 0);
    }

    @Test
    public void aRemovedTileLeavesTheFurniAtItsHeight() {
        FloorPlanChange change = new FloorPlanChange("5", "x");

        assertTrue(change.removesTileUnder(0, 0, 1, 1));
        assertEquals(0, lift(change, 0, 0, 1, 1), 0);
    }

    @Test
    public void aFurniOverNoTileIsNotLiftedWhenATileAppearsUnderIt() {
        FloorPlanChange change = new FloorPlanChange("x", "4");

        assertFalse(change.removesTileUnder(0, 0, 1, 1));
        assertEquals(0, lift(change, 0, 0, 1, 1), 0);
    }

    @Test
    public void aFurniThatLostOneOfItsTilesIsNotMovedByTheOthers() {
        assertEquals(0, lift(new FloorPlanChange("05", "3x"), 0, 0, 2, 1), 0);
    }

    @Test
    public void whatStandsOnATableGoesWithTheTable() {
        FloorPlanChange raised = new FloorPlanChange("00\r00", "00\r02");
        int[][] tableAndVase = {{0, 0, 1, 1}, {0, 0, 2, 2}};

        assertArrayEquals(new double[]{2, 2}, raised.liftsOf(tableAndVase, new double[]{1.5, 0}), 0);

        FloorPlanChange lowered = new FloorPlanChange("01", "00");
        int[][] shelfAndBook = {{0, 0, 2, 1}, {0, 0, 1, 1}};

        assertArrayEquals(new double[]{-1, -1}, lowered.liftsOf(shelfAndBook, new double[]{1, 2}), 0);
    }

    @Test
    public void aChairOnARugStaysOnTheRugWhicheverComesFirst() {
        FloorPlanChange change = new FloorPlanChange("000", "002");

        assertArrayEquals(new double[]{2, 2}, change.liftsOf(new int[][]{{0, 0, 1, 1}, {0, 0, 3, 1}}, new double[]{0, 0}), 0);
        assertArrayEquals(new double[]{2, 2}, change.liftsOf(new int[][]{{0, 0, 3, 1}, {0, 0, 1, 1}}, new double[]{0, 0}), 0);
    }

    @Test
    public void furniSideBySideMoveOnTheirOwn() {
        FloorPlanChange change = new FloorPlanChange("00", "03");

        assertArrayEquals(new double[]{0, 3}, change.liftsOf(new int[][]{{0, 0, 1, 1}, {1, 0, 1, 1}}, new double[]{0, 0}), 0);
    }

    @Test
    public void whatStandsOnAFurniLeftOverARemovedTileStaysWithIt() {
        FloorPlanChange change = new FloorPlanChange("00", "x0");
        int[][] tableAndVase = {{0, 0, 2, 1}, {1, 0, 1, 1}};

        assertArrayEquals(new double[]{0, 0}, change.liftsOf(tableAndVase, new double[]{0, 1}), 0);
    }

    @Test
    public void removingAnyTileOfTheFootprintCounts() {
        FloorPlanChange change = new FloorPlanChange("00\r00", "00\r0x");

        assertTrue(change.removesTileUnder(0, 0, 2, 2));
        assertFalse(change.removesTileUnder(0, 0, 2, 1));
        assertFalse(change.removesTileUnder(0, 0, 1, 2));
    }

    @Test
    public void aTileCutOffByASmallerMapIsRemoved() {
        FloorPlanChange change = new FloorPlanChange("000\r000", "00");

        assertTrue(change.removesTileUnder(2, 0, 1, 1));
        assertTrue(change.removesTileUnder(0, 1, 1, 1));
        assertFalse(change.removesTileUnder(1, 0, 1, 1));
    }

    @Test
    public void aChangedHeightIsNotARemoval() {
        assertFalse(new FloorPlanChange("0", "7").removesTileUnder(0, 0, 1, 1));
    }

    @Test
    public void thePlanIsSavedAsSentWhenNoFurniNeedsMoreRoom() {
        FloorPlanChange change = new FloorPlanChange("000\r000\r000", "01\r0x");

        assertEquals("01\r0x", change.heightmapCovering(0, 0));
        assertEquals("01\r0x", change.heightmapCovering(2, 2));
    }

    @Test
    public void aSmallerPlanIsWidenedWithVoidTilesUpToTheFurniLeftInPlace() {
        FloorPlanChange change = new FloorPlanChange("000\r000\r000", "01\r0x");

        assertEquals("01x\r0xx\rxxx", change.heightmapCovering(3, 3));
        assertEquals("01\r0x\rxx", change.heightmapCovering(1, 3));
    }

    @Test
    public void thePlanNeverGrowsPastTheOldMap() {
        FloorPlanChange change = new FloorPlanChange("00\r00", "0");

        assertEquals("0x\rxx", change.heightmapCovering(9, 9));
    }

    @Test
    public void storedMapsWithCrLfRowsReadLikeTheEditorOnes() {
        FloorPlanChange change = new FloorPlanChange("01\r\n23", "11\r33");

        assertEquals(1, lift(change, 0, 0, 1, 1), 0);
        assertEquals(0, lift(change, 1, 1, 1, 1), 0);
    }
}
