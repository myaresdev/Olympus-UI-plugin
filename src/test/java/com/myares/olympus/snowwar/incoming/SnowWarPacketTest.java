package com.myares.olympus.snowwar.incoming;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SnowWarPacketTest {

    @Test
    public void acceptsTheFieldsWithOrWithoutTheTurnInts() {
        assertTrue("worldX, worldY", SnowWarPacket.hasInts(8, 2));
        assertTrue("+ turn", SnowWarPacket.hasInts(12, 2));
        assertTrue("+ turn, subturn", SnowWarPacket.hasInts(16, 2));
        assertTrue(SnowWarPacket.hasInts(0, 0));
        assertTrue("make snowball with turn, subturn", SnowWarPacket.hasInts(8, 0));
    }

    @Test
    public void rejectsTruncatedOversizedOrRaggedPayloads() {
        // A truncated walk used to read as (x, 0).
        assertFalse(SnowWarPacket.hasInts(4, 2));
        assertFalse(SnowWarPacket.hasInts(20, 2));
        assertFalse(SnowWarPacket.hasInts(9, 2));
        assertFalse(SnowWarPacket.hasInts(7, 2));
    }

    @Test
    public void acceptsChatOnlyWhenTheLengthPrefixMatchesThePayload() {
        assertTrue(SnowWarPacket.isWholeString(2 + 5, 5, 400));
        assertFalse("prefix longer than payload", SnowWarPacket.isWholeString(2 + 5, 9, 400));
        assertFalse("trailing bytes", SnowWarPacket.isWholeString(2 + 5 + 3, 5, 400));
        assertFalse("too long", SnowWarPacket.isWholeString(2 + 5, 5, 4));
        assertFalse("empty payload", SnowWarPacket.isWholeString(0, -1, 400));
    }

    @Test
    public void validatesTrajectoriesAndArenaCoordinates() {
        for (int trajectory = 0; trajectory <= 3; trajectory++) {
            assertTrue(SnowWarPacket.isTrajectory(trajectory));
        }
        assertFalse(SnowWarPacket.isTrajectory(-1));
        assertFalse(SnowWarPacket.isTrajectory(4));

        assertTrue(SnowWarPacket.isInArena(50, 50, 0, 0));
        assertTrue(SnowWarPacket.isInArena(50, 50, 49 * 3200, 49 * 3200));
        assertTrue(SnowWarPacket.isInArena(50, 50, 50 * 3200, 50 * 3200));
        assertFalse(SnowWarPacket.isInArena(50, 50, -1, 100));
        assertFalse(SnowWarPacket.isInArena(50, 50, 100, 50 * 3200 + 1));
        assertFalse(SnowWarPacket.isInArena(50, 50, Integer.MAX_VALUE, 0));
    }
}
