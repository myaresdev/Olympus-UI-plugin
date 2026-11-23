package com.myares.olympus.battlepass;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class BattlePassEditsTest {
    private static List<BattlePassTask.Level> levels(int... goalsAndPoints) {
        List<BattlePassTask.Level> levels = new ArrayList<>();

        for (int i = 0; i + 1 < goalsAndPoints.length; i += 2) {
            levels.add(new BattlePassTask.Level(goalsAndPoints[i], goalsAndPoints[i + 1]));
        }

        return levels;
    }

    @Test
    public void acceptsASeasonAndTrimsItsTexts() {
        BattlePassEdits.Season season = BattlePassEdits.season(0, "  Stagione 2  ", null, 100, 200);

        assertNotNull(season);
        assertEquals(0, season.id);
        assertEquals("Stagione 2", season.name);
        assertEquals("", season.description);
        assertEquals(100, season.startsAt);
        assertEquals(200, season.endsAt);
    }

    @Test
    public void refusesASeasonWithoutANameOrThatEndsBeforeItStarts() {
        assertNull(BattlePassEdits.season(0, "   ", "", 100, 200));
        assertNull(BattlePassEdits.season(0, "Stagione", "", 200, 200));
        assertNull(BattlePassEdits.season(0, "Stagione", "", 0, 200));
        assertNull(BattlePassEdits.season(-1, "Stagione", "", 100, 200));
    }

    @Test
    public void cutsTextsToTheColumnLength() {
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < 300; i++) name.append('x');

        BattlePassEdits.Season season = BattlePassEdits.season(1, name.toString(), name.toString(), 100, 200);

        assertEquals(BattlePassEdits.NAME_LENGTH, season.name.length());
        assertEquals(BattlePassEdits.TEXT_LENGTH, season.description.length());
    }

    @Test
    public void keepsOnlyTheFieldsTheRewardTypeUses() {
        BattlePassEdits.Tier credits = BattlePassEdits.tier(5, 2, false, 800, BattlePassTier.REWARD_CREDITS, 300, 9, "ignored");

        assertEquals(5, credits.id);
        assertEquals(0, credits.pointsType);
        assertEquals("", credits.data);

        BattlePassEdits.Tier points = BattlePassEdits.tier(-4, 2, true, 800, BattlePassTier.REWARD_POINTS, 10, 5, "ignored");

        assertEquals(0, points.id);
        assertTrue(points.premium);
        assertEquals(5, points.pointsType);
        assertEquals("", points.data);

        BattlePassEdits.Tier badge = BattlePassEdits.tier(0, 3, false, 1200, BattlePassTier.REWARD_BADGE, 0, 0, " ACH_Test1 ");

        assertEquals("ACH_Test1", badge.data);
        assertEquals(1, badge.amount);
    }

    @Test
    public void refusesATierThatCannotBeHandedOut() {
        assertNull(BattlePassEdits.tier(0, 0, false, 400, BattlePassTier.REWARD_CREDITS, 100, 0, ""));
        assertNull(BattlePassEdits.tier(0, 1, false, -1, BattlePassTier.REWARD_CREDITS, 100, 0, ""));
        assertNull(BattlePassEdits.tier(0, 1, false, 400, BattlePassTier.REWARD_CREDITS, 0, 0, ""));
        assertNull(BattlePassEdits.tier(0, 1, false, 400, "gold", 100, 0, ""));
        assertNull(BattlePassEdits.tier(0, 1, false, 400, BattlePassTier.REWARD_BADGE, 1, 0, "  "));
        assertNull(BattlePassEdits.tier(0, 1, false, 400, BattlePassTier.REWARD_FURNI, 1, 0, null));
    }

    @Test
    public void allowsOneRewardPerLevelOnEachTrack() {
        BattlePassEdits.Tier free = BattlePassEdits.tier(0, 1, false, 400, BattlePassTier.REWARD_CREDITS, 100, 0, "");
        BattlePassEdits.Tier premium = BattlePassEdits.tier(0, 1, true, 400, BattlePassTier.REWARD_CREDITS, 100, 0, "");

        assertTrue(BattlePassEdits.distinctSlots(Arrays.asList(free, premium)));
        assertFalse(BattlePassEdits.distinctSlots(Arrays.asList(free, premium, free)));
        assertTrue(BattlePassEdits.distinctSlots(Collections.<BattlePassEdits.Tier>emptyList()));
    }

    @Test
    public void sortsTheLevelsOfATaskByGoal() {
        BattlePassEdits.Task task = BattlePassEdits.task(7, BattlePassTask.CHAT, " Fatti sentire ", null, levels(50, 100, 10, 50));

        assertNotNull(task);
        assertEquals(7, task.id);
        assertEquals("Fatti sentire", task.title);
        assertEquals("", task.description);
        assertEquals(10, task.levels.get(0).goal);
        assertEquals(50, task.levels.get(1).goal);
    }

    @Test
    public void acceptsEveryTypeTheServerCounts() {
        for (String type : BattlePassTask.TYPES) {
            assertNotNull(type, BattlePassEdits.task(0, type, "Compito", "", levels(1, 10)));
        }
    }

    @Test
    public void refusesATaskNobodyCouldComplete() {
        assertNull(BattlePassEdits.task(0, "sleep", "Dormi", "", levels(1, 10)));
        assertNull(BattlePassEdits.task(0, BattlePassTask.CHAT, "  ", "", levels(1, 10)));
        assertNull(BattlePassEdits.task(0, BattlePassTask.CHAT, "Chatta", "", levels()));
        assertNull(BattlePassEdits.task(0, BattlePassTask.CHAT, "Chatta", "", levels(0, 10)));
        assertNull(BattlePassEdits.task(0, BattlePassTask.CHAT, "Chatta", "", levels(5, 10, 5, 20)));
        assertNull(BattlePassEdits.task(0, BattlePassTask.CHAT, "Chatta", "", levels(5, -1)));

        int[] tooMany = new int[(BattlePassEdits.MAX_TASK_LEVELS + 1) * 2];
        for (int i = 0; i < tooMany.length; i += 2) {
            tooMany[i] = i + 1;
            tooMany[i + 1] = 10;
        }

        assertNull(BattlePassEdits.task(0, BattlePassTask.CHAT, "Chatta", "", levels(tooMany)));
    }

    @Test
    public void refusesNumbersAboveTheCeilings() {
        int over = BattlePassEdits.MAX_NUMBER + 1;

        assertNotNull(BattlePassEdits.tier(0, 1, false, BattlePassEdits.MAX_NUMBER, BattlePassTier.REWARD_CREDITS, BattlePassEdits.MAX_NUMBER, 0, ""));
        assertNull(BattlePassEdits.tier(0, 1, false, over, BattlePassTier.REWARD_CREDITS, 1, 0, ""));
        assertNull(BattlePassEdits.tier(0, 1, false, 0, BattlePassTier.REWARD_CREDITS, over, 0, ""));
        assertNotNull(BattlePassEdits.tier(0, 1, false, 0, BattlePassTier.REWARD_FURNI, BattlePassEdits.MAX_FURNI_AMOUNT, 0, "throne"));
        assertNull(BattlePassEdits.tier(0, 1, false, 0, BattlePassTier.REWARD_FURNI, BattlePassEdits.MAX_FURNI_AMOUNT + 1, 0, "throne"));
        assertNull(BattlePassEdits.task(0, BattlePassTask.CHAT, "Chat", "", levels(over, 10)));
        assertNull(BattlePassEdits.task(0, BattlePassTask.CHAT, "Chat", "", levels(5, over)));
    }

    @Test
    public void refusesTheSameIdTwiceButAnyNumberOfNewRows() {
        assertTrue(BattlePassEdits.distinctIds(Arrays.asList(0, 0, 3, 4)));
        assertFalse(BattlePassEdits.distinctIds(Arrays.asList(3, 0, 3)));
    }
}
