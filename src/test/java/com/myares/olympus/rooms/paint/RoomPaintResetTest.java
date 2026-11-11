package com.myares.olympus.rooms.paint;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RoomPaintResetTest {
    @Test
    public void resetSendsNoPaintSoTheRendererAppliesItsConfiguredDefault() {
        assertEquals("0.0", RoomPaintReset.NONE);
        assertEquals(RoomPaintReset.NONE, RoomPaintReset.DEFAULT_FLOOR);
        assertEquals(RoomPaintReset.NONE, RoomPaintReset.DEFAULT_WALLPAPER);
    }
}
