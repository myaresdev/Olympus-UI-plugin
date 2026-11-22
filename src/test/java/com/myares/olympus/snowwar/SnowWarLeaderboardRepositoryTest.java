package com.myares.olympus.snowwar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.DayOfWeek;
import java.time.temporal.ChronoUnit;
import org.junit.Test;

public class SnowWarLeaderboardRepositoryTest {

    @Test
    public void usesUtcIsoWeeksAndARealResetDeadline() {
        assertEquals(DayOfWeek.MONDAY, SnowWarLeaderboardRepository.weekStart(0).getDayOfWeek());
        assertEquals(
                1,
                ChronoUnit.WEEKS.between(
                        SnowWarLeaderboardRepository.weekStart(1), SnowWarLeaderboardRepository.weekStart(0)));
        assertTrue(SnowWarLeaderboardRepository.minutesUntilReset() >= 0);
        assertTrue(SnowWarLeaderboardRepository.minutesUntilReset() <= 7 * 24 * 60);
    }
}
