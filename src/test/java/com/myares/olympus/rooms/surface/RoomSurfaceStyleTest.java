package com.myares.olympus.rooms.surface;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RoomSurfaceStyleTest {
    @Test
    public void clampsAlphaAndRejectsTintsOutsideRgb() {
        RoomSurfaceStyle style = new RoomSurfaceStyle(7, 140, 0x1000000, -5, 0x336699, -1);
        assertEquals(100, style.floorAlpha);
        assertEquals(RoomSurfaceStyle.NO_TINT, style.floorTint);
        assertEquals(0, style.wallAlpha);
        assertEquals(0x336699, style.wallTint);
    }

    @Test
    public void fullOpacityWithoutTintIsTheDefault() {
        assertTrue(RoomSurfaceStyle.defaults(7).isDefault());
        assertTrue(new RoomSurfaceStyle(7, 100, -1, 100, -1, -1).isDefault());
        assertFalse(new RoomSurfaceStyle(7, 100, 0xFFFFFF, 100, -1, -1).isDefault());
        assertFalse(new RoomSurfaceStyle(7, 99, -1, 100, -1, -1).isDefault());
    }

    @Test
    public void aBackgroundColourIsAnOverrideAndBlackIsNot() {
        RoomSurfaceStyle sky = new RoomSurfaceStyle(7, 100, -1, 100, -1, 0x87CEEB);
        assertEquals(0x87CEEB, sky.backgroundColor);
        assertFalse(sky.isDefault());

        assertTrue(new RoomSurfaceStyle(7, 100, -1, 100, -1, 0x000000).isDefault());
        assertEquals(RoomSurfaceStyle.NO_TINT, new RoomSurfaceStyle(7, 100, -1, 100, -1, 0x1000000).backgroundColor);
        assertEquals(RoomSurfaceStyle.NO_TINT, RoomSurfaceStyle.defaults(7).backgroundColor);
    }
}
