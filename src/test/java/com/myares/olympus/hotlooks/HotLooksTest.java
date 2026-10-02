package com.myares.olympus.hotlooks;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class HotLooksTest {
    @Test
    public void zeroOrNegativeFallsBackToTheOfficialTwenty() {
        assertEquals(20, HotLooks.clampCount(0));
        assertEquals(20, HotLooks.clampCount(-3));
    }

    @Test
    public void requestsAreCappedAtTheTableBound() {
        assertEquals(7, HotLooks.clampCount(7));
        assertEquals(HotLooks.MAX_COUNT, HotLooks.clampCount(999));
    }
}
