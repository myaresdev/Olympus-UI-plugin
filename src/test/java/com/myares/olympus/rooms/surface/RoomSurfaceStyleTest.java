package com.myares.olympus.rooms.surface;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RoomSurfaceStyleTest {
    @Test
    public void clampsAlphaAndRejectsTintsOutsideRgb() {
        RoomSurfaceStyle style = new RoomSurfaceStyle(7, 140, 0x1000000, -5, 0x336699);
        assertEquals(100, style.floorAlpha);
        assertEquals(RoomSurfaceStyle.NO_TINT, style.floorTint);
        assertEquals(0, style.wallAlpha);
        assertEquals(0x336699, style.wallTint);
    }

    @Test
    public void fullOpacityWithoutTintIsTheDefault() {
        assertTrue(RoomSurfaceStyle.defaults(7).isDefault());
        assertTrue(new RoomSurfaceStyle(7, 100, -1, 100, -1).isDefault());
        assertFalse(new RoomSurfaceStyle(7, 100, 0xFFFFFF, 100, -1).isDefault());
        assertFalse(new RoomSurfaceStyle(7, 99, -1, 100, -1).isDefault());
    }
}
