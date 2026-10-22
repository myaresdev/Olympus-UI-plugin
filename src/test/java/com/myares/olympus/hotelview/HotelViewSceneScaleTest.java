package com.myares.olympus.hotelview;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class HotelViewSceneScaleTest {
    @Test
    public void zeroOrNegativeMeansTheDefault() {
        assertEquals(100, HotelViewLanding.Scene.clampScale(0));
        assertEquals(100, HotelViewLanding.Scene.clampScale(-1));
    }

    @Test
    public void valuesAreKeptInsideTheAllowedRange() {
        assertEquals(10, HotelViewLanding.Scene.clampScale(3));
        assertEquals(400, HotelViewLanding.Scene.clampScale(9000));
        assertEquals(135, HotelViewLanding.Scene.clampScale(135));
    }

    @Test
    public void theEmptySceneShipsAtNaturalSize() {
        assertEquals(100, HotelViewLanding.Scene.EMPTY.leftScale);
        assertEquals(100, HotelViewLanding.Scene.EMPTY.rightScale);
        assertEquals(100, HotelViewLanding.Scene.EMPTY.drapeScale);
    }
}
