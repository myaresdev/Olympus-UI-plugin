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
        assertEquals(100, HotelViewLanding.Scene.EMPTY.avatarScale);
    }

    @Test
    public void theAvatarFacesSouthEastUnlessToldOtherwise() {
        assertEquals(2, HotelViewLanding.Scene.EMPTY.avatarDirection);
        assertEquals(2, HotelViewLanding.Scene.clampDirection(-1));
        assertEquals(2, HotelViewLanding.Scene.clampDirection(8));
        assertEquals(6, HotelViewLanding.Scene.clampDirection(6));
    }

    @Test
    public void unknownAnimationsFallBackToStanding() {
        assertEquals("", HotelViewLanding.Scene.normalizeAnimation(null));
        assertEquals("", HotelViewLanding.Scene.normalizeAnimation("moonwalk"));
        assertEquals("dance2", HotelViewLanding.Scene.normalizeAnimation("dance2"));
        assertEquals("wave", HotelViewLanding.Scene.normalizeAnimation("wave"));
    }

    @Test
    public void theHallOfFameShowsTenRanksUnlessTheOwnerPicksAnotherSize() {
        assertEquals(10, HotelViewLanding.Scene.EMPTY.hallOfFameCount);
        assertEquals(10, HotelViewLanding.Scene.clampHallOfFameCount(0));
        assertEquals(10, HotelViewLanding.Scene.clampHallOfFameCount(-3));
        assertEquals(5, HotelViewLanding.Scene.clampHallOfFameCount(5));
        assertEquals(20, HotelViewLanding.Scene.clampHallOfFameCount(20));
        assertEquals(20, HotelViewLanding.Scene.clampHallOfFameCount(500));
    }

    @Test
    public void theHallOfFameLayoutIsKeptOnlyWhenItIsAJsonArray() {
        assertEquals("", HotelViewLanding.Scene.normalizeHallOfFameLayout(null));
        assertEquals("", HotelViewLanding.Scene.normalizeHallOfFameLayout("{\"x\":1}"));
        assertEquals("", HotelViewLanding.Scene.normalizeHallOfFameLayout("[not json"));
        assertEquals("[{\"x\":10,\"y\":20}]", HotelViewLanding.Scene.normalizeHallOfFameLayout("[{\"x\":10,\"y\":20}]"));

        StringBuilder huge = new StringBuilder("[");
        while (huge.length() < HotelViewLanding.Scene.MAX_HALL_OF_FAME_LAYOUT_LENGTH) huge.append("1,");
        assertEquals("", HotelViewLanding.Scene.normalizeHallOfFameLayout(huge.append("1]").toString()));
    }
}
