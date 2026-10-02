package com.myares.olympus.catalog;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ClubExtendConfirmEventTest {
    @Test
    public void expiredOrMissingSubscriptionReportsZeroDays() {
        assertEquals(0, ClubExtendConfirmEvent.daysRemaining(0));
        assertEquals(0, ClubExtendConfirmEvent.daysRemaining(-5));
    }

    @Test
    public void aRunningSubscriptionNeverReportsZero() {
        assertEquals(1, ClubExtendConfirmEvent.daysRemaining(60));
        assertEquals(1, ClubExtendConfirmEvent.daysRemaining(86399));
        assertEquals(2, ClubExtendConfirmEvent.daysRemaining(2 * 86400 + 10));
    }
}
