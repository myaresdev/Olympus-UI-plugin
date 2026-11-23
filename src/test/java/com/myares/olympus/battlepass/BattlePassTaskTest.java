package com.myares.olympus.battlepass;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class BattlePassTaskTest {
    private static BattlePassTask task(int id) {
        return new BattlePassTask(id, BattlePassTask.VISIT_ROOMS, "Esplora", "",
                Arrays.asList(new BattlePassTask.Level(20, 150), new BattlePassTask.Level(1, 50), new BattlePassTask.Level(5, 100)));
    }

    @Test
    public void paysEveryLevelTheCounterHasReached() {
        BattlePassTask task = task(1);

        assertEquals(0, task.pointsFor(0));
        assertEquals(50, task.pointsFor(1));
        assertEquals(50, task.pointsFor(4));
        assertEquals(150, task.pointsFor(5));
        assertEquals(300, task.pointsFor(20));
        assertEquals(300, task.pointsFor(999));
    }

    @Test
    public void stopsCountingAtTheLastGoal() {
        assertEquals(20, task(1).maxGoal());
        assertEquals(0, new BattlePassTask(2, BattlePassTask.CHAT, "Vuoto", "", Collections.<BattlePassTask.Level>emptyList()).maxGoal());
    }

    @Test
    public void addsTheTaskPointsOfTheSeasonOnly() {
        BattlePassSeason season = new BattlePassSeason(1, "Stagione", "", 1, 2,
                Collections.<BattlePassTier>emptyList(), Arrays.asList(task(1), task(2)));

        Map<Integer, Integer> counters = new HashMap<>();
        counters.put(1, 5);
        counters.put(2, 1);
        counters.put(99, 500);

        BattlePassProgress progress = new BattlePassProgress(0, 0, new HashSet<Integer>(), counters);

        assertEquals(200, progress.getTaskXp(season, 0));
        assertEquals(0, progress.getTaskProgress(task(3), 0));
    }

    @Test
    public void readsLoginDaysAndMinutesOnlineInsteadOfACounter() {
        BattlePassTask days = new BattlePassTask(1, BattlePassTask.LOGIN_DAYS, "Fedele", "",
                Arrays.asList(new BattlePassTask.Level(3, 50), new BattlePassTask.Level(7, 100)));
        BattlePassTask minutes = new BattlePassTask(2, BattlePassTask.ONLINE_TIME, "Di casa", "",
                Arrays.asList(new BattlePassTask.Level(60, 50), new BattlePassTask.Level(120, 150)));
        BattlePassSeason season = new BattlePassSeason(1, "Stagione", "", 1, 2,
                Collections.<BattlePassTier>emptyList(), Arrays.asList(days, minutes));

        Map<Integer, Integer> counters = new HashMap<>();
        counters.put(1, 999);
        counters.put(2, 999);

        BattlePassProgress progress = new BattlePassProgress(3, 600, new HashSet<Integer>(), counters);

        assertEquals(3, progress.getTaskProgress(days, 7199));
        assertEquals(119, progress.getTaskProgress(minutes, 7199));
        assertEquals(100, progress.getTaskXp(season, 7199));
        assertEquals(250, progress.getTaskXp(season, 7200));
    }

    @Test
    public void keepsEveryTypeNameWithinTheColumn() {
        assertEquals(13, BattlePassTask.TYPES.size());

        for (String type : BattlePassTask.TYPES) {
            assertTrue(type, type.length() <= 16);
        }
    }

    @Test
    public void findsATierByLevelAndTrack() {
        BattlePassTier free = new BattlePassTier(1, 4, false, 100, BattlePassTier.REWARD_CREDITS, 10, 0, "");
        BattlePassTier premium = new BattlePassTier(2, 4, true, 100, BattlePassTier.REWARD_CREDITS, 10, 0, "");
        BattlePassSeason season = new BattlePassSeason(1, "Stagione", "", 1, 2,
                Arrays.asList(free, premium), Collections.<BattlePassTask>emptyList());

        assertSame(free, season.getTier(4, false));
        assertSame(premium, season.getTier(4, true));
        assertNull(season.getTier(5, false));
    }
}
