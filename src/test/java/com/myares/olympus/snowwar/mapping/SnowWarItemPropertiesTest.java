package com.myares.olympus.snowwar.mapping;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SnowWarItemPropertiesTest {

    @Test
    public void furniCollisionGrowsWithTheStackHeightAndNeverDropsBelowHalfATile() {
        assertEquals(1150, SnowWarItemProperties.furniCollisionHeight(0));
        assertEquals(1150, SnowWarItemProperties.furniCollisionHeight(0.5));
        assertEquals(2300, SnowWarItemProperties.furniCollisionHeight(1));
        assertEquals(3450, SnowWarItemProperties.furniCollisionHeight(1.5));
    }

    @Test
    public void anUnknownClassnameIsATreeSizedObstacle() {
        assertEquals(4600, SnowWarItemProperties.UNKNOWN_COLLISION_HEIGHT);
        assertEquals(3, SnowWarItemProperties.BLOCKING_WALKABLE_HEIGHT);
    }
}
