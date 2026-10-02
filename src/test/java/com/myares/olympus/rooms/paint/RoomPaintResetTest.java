package com.myares.olympus.rooms.paint;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RoomPaintResetTest {
    @Test
    public void clientDefaultsMatchTheRendererFallbacks() {
        assertEquals("111", RoomPaintReset.DEFAULT_FLOOR);
        assertEquals("201", RoomPaintReset.DEFAULT_WALLPAPER);
        assertEquals("0.0", RoomPaintReset.NONE);
    }
}
