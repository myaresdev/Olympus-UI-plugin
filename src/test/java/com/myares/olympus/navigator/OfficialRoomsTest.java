package com.myares.olympus.navigator;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class OfficialRoomsTest {
    @Test
    public void zeroOrNegativeFallsBackToTheDefault() {
        assertEquals(OfficialRooms.DEFAULT_MAX, OfficialRooms.clampMax(0));
        assertEquals(OfficialRooms.DEFAULT_MAX, OfficialRooms.clampMax(-1));
    }

    @Test
    public void requestsAreCappedAtOneHundred() {
        assertEquals(7, OfficialRooms.clampMax(7));
        assertEquals(100, OfficialRooms.clampMax(500));
    }
}
