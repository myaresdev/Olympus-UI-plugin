package com.myares.olympus.profile;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class UserProfileLevelTest {
    @Test
    public void levelIsTheCountOfThresholdsReached() {
        UserProfileLevel level = UserProfileLevel.of(160, "0,50,150,300");

        assertEquals(3, level.level());
        assertEquals(300, level.nextLevelStart());
    }

    @Test
    public void scoreBelowTheFirstThresholdIsLevelZero() {
        UserProfileLevel level = UserProfileLevel.of(10, "50,150");

        assertEquals(0, level.level());
        assertEquals(50, level.nextLevelStart());
    }

    @Test
    public void topLevelReportsTheScoreItselfAsNextStart() {
        UserProfileLevel level = UserProfileLevel.of(9000, "0,50,150");

        assertEquals(3, level.level());
        assertEquals(9000, level.nextLevelStart());
    }

    @Test
    public void malformedThresholdsFallBackToTheDefaults() {
        UserProfileLevel broken = UserProfileLevel.of(500, "0,abc,10");
        UserProfileLevel unsorted = UserProfileLevel.of(500, "0,300,100");
        UserProfileLevel expected = UserProfileLevel.of(500, UserProfileLevel.DEFAULT_THRESHOLDS);

        assertEquals(expected.level(), broken.level());
        assertEquals(expected.level(), unsorted.level());
        assertEquals(5, expected.level());
        assertEquals(800, expected.nextLevelStart());
    }

    @Test
    public void onlineStatusHidesTheUserOnlyFromOthers() {
        assertEquals(OlympusUserProfileComposer.ONLINE_STATUS_OFFLINE, OlympusUserProfileComposer.onlineStatus(false, false, false));
        assertEquals(OlympusUserProfileComposer.ONLINE_STATUS_ONLINE, OlympusUserProfileComposer.onlineStatus(true, false, false));
        assertEquals(OlympusUserProfileComposer.ONLINE_STATUS_OFFLINE, OlympusUserProfileComposer.onlineStatus(true, true, false));
        assertEquals(OlympusUserProfileComposer.ONLINE_STATUS_HIDDEN, OlympusUserProfileComposer.onlineStatus(true, true, true));
    }
}
