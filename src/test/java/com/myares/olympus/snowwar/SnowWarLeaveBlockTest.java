package com.myares.olympus.snowwar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SnowWarLeaveBlockTest {

    @Test
    public void aLeaveBlockCountsDownAndAZeroBlockDoesNothing() {
        SnowWarManager manager = SnowWarManager.getInstance();
        int userId = 987_654_321;

        assertEquals(0, manager.getBlockSecondsLeft(userId));

        manager.blockUser(userId, 0);
        assertEquals(0, manager.getBlockSecondsLeft(userId));

        manager.blockUser(userId, 180);
        int left = manager.getBlockSecondsLeft(userId);
        assertTrue("left=" + left, left > 178 && left <= 180);

        manager.blockUser(userId, -1);
        assertTrue("a non-positive block keeps the running one", manager.getBlockSecondsLeft(userId) > 0);
    }
}
