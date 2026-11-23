package com.myares.olympus.battlepass;

import com.eu.habbo.messages.ServerMessage;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BattlePassComposerTest {
    private static String readString(ByteBuf buf) {
        byte[] data = new byte[buf.readShort()];
        buf.readBytes(data);
        return new String(data, StandardCharsets.UTF_8);
    }

    private static ByteBuf body(BattlePassSeason season, BattlePassProgress progress, int xp, boolean premium) {
        ServerMessage message = new ServerMessage(BattlePassManager.BATTLE_PASS);
        BattlePassComposer.write(message, season, progress, xp, 7200, 100, 60, premium);

        ByteBuf buf = message.get();
        assertEquals(buf.readableBytes() - 4, buf.readInt());
        assertEquals(BattlePassManager.BATTLE_PASS, buf.readShort());
        return buf;
    }

    private static BattlePassSeason season() {
        return new BattlePassSeason(3, "Stagione 3", "Caffè e premi", 1000, 2000,
                Arrays.asList(
                        new BattlePassTier(11, 1, false, 400, BattlePassTier.REWARD_CREDITS, 100, 0, ""),
                        new BattlePassTier(12, 1, true, 400, BattlePassTier.REWARD_POINTS, 5, 5, ""),
                        new BattlePassTier(13, 2, false, 800, BattlePassTier.REWARD_BADGE, 1, 0, "ACH_Test1")),
                Collections.singletonList(new BattlePassTask(21, BattlePassTask.VISIT_ROOMS, "Esplora", "Entra in stanze diverse.",
                        Arrays.asList(new BattlePassTask.Level(5, 100), new BattlePassTask.Level(1, 50)))));
    }

    private static BattlePassProgress progress(int taskProgress, Integer... claimedTierIds) {
        Map<Integer, Integer> tasks = new HashMap<>();
        tasks.put(21, taskProgress);

        return new BattlePassProgress(4, 7200, new HashSet<>(Arrays.asList(claimedTierIds)), tasks);
    }

    @Test
    public void sendsOnlyTheFlagWithoutASeason() {
        ByteBuf buf = body(null, null, 0, false);
        try {
            assertFalse(buf.readBoolean());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void writesEveryFieldInTheOrderTheClientReads() {
        ByteBuf buf = body(season(), progress(9, 11), 500, true);
        try {
            assertTrue(buf.readBoolean());
            assertEquals(3, buf.readInt());
            assertEquals("Stagione 3", readString(buf));
            assertEquals("Caffè e premi", readString(buf));
            assertEquals(2000, buf.readInt());
            assertEquals(500, buf.readInt());
            assertEquals(4, buf.readInt());
            assertEquals(120, buf.readInt());
            assertEquals(100, buf.readInt());
            assertEquals(60, buf.readInt());
            assertTrue(buf.readBoolean());

            assertEquals(3, buf.readInt());

            assertEquals(1, buf.readInt());
            assertFalse(buf.readBoolean());
            assertEquals(400, buf.readInt());
            assertEquals(BattlePassTier.REWARD_CREDITS, readString(buf));
            assertEquals(100, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals("", readString(buf));
            assertFalse(buf.readBoolean());
            assertTrue(buf.readBoolean());

            assertEquals(1, buf.readInt());
            assertTrue(buf.readBoolean());
            assertEquals(400, buf.readInt());
            assertEquals(BattlePassTier.REWARD_POINTS, readString(buf));
            assertEquals(5, buf.readInt());
            assertEquals(5, buf.readInt());
            assertEquals("", readString(buf));
            assertTrue(buf.readBoolean());
            assertFalse(buf.readBoolean());

            assertEquals(2, buf.readInt());
            assertFalse(buf.readBoolean());
            assertEquals(800, buf.readInt());
            assertEquals(BattlePassTier.REWARD_BADGE, readString(buf));
            assertEquals(1, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals("ACH_Test1", readString(buf));
            assertFalse(buf.readBoolean());
            assertFalse(buf.readBoolean());

            assertEquals(1, buf.readInt());
            assertEquals(21, buf.readInt());
            assertEquals(BattlePassTask.VISIT_ROOMS, readString(buf));
            assertEquals("Esplora", readString(buf));
            assertEquals("Entra in stanze diverse.", readString(buf));
            assertEquals(5, buf.readInt());
            assertEquals(2, buf.readInt());
            assertEquals(1, buf.readInt());
            assertEquals(50, buf.readInt());
            assertEquals(5, buf.readInt());
            assertEquals(100, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void sendsTheSeasonCountersAsTheProgressOfTheirTasks() {
        BattlePassSeason season = new BattlePassSeason(3, "Stagione 3", "", 1000, 2000,
                Collections.<BattlePassTier>emptyList(),
                Arrays.asList(
                        new BattlePassTask(31, BattlePassTask.LOGIN_DAYS, "Fedele", "",
                                Collections.singletonList(new BattlePassTask.Level(7, 100))),
                        new BattlePassTask(32, BattlePassTask.ONLINE_TIME, "Di casa", "",
                                Arrays.asList(new BattlePassTask.Level(60, 50), new BattlePassTask.Level(90, 100)))));

        ByteBuf buf = body(season, progress(0), 500, false);
        try {
            assertTrue(buf.readBoolean());
            buf.readInt();
            readString(buf);
            readString(buf);
            for (int i = 0; i < 6; i++) buf.readInt();
            assertFalse(buf.readBoolean());
            assertEquals(0, buf.readInt());
            assertEquals(2, buf.readInt());

            assertEquals(31, buf.readInt());
            assertEquals(BattlePassTask.LOGIN_DAYS, readString(buf));
            readString(buf);
            readString(buf);
            assertEquals(4, buf.readInt());
            assertEquals(1, buf.readInt());
            buf.readInt();
            buf.readInt();

            assertEquals(32, buf.readInt());
            assertEquals(BattlePassTask.ONLINE_TIME, readString(buf));
            readString(buf);
            readString(buf);
            // 7200 seconds are 120 minutes: never past the last goal.
            assertEquals(90, buf.readInt());
        } finally {
            buf.release();
        }
    }

    @Test
    public void keepsAPremiumTierLockedForWhoIsNotPremium() {
        ByteBuf buf = body(season(), progress(0), 500, false);
        try {
            assertTrue(buf.readBoolean());
            buf.readInt();
            readString(buf);
            readString(buf);
            for (int i = 0; i < 6; i++) buf.readInt();
            assertFalse(buf.readBoolean());
            assertEquals(3, buf.readInt());

            boolean[] claimable = new boolean[3];

            for (int i = 0; i < 3; i++) {
                buf.readInt();
                buf.readBoolean();
                buf.readInt();
                readString(buf);
                buf.readInt();
                buf.readInt();
                readString(buf);
                claimable[i] = buf.readBoolean();
                assertFalse(buf.readBoolean());
            }

            assertTrue(claimable[0]);
            assertFalse(claimable[1]);
            assertFalse(claimable[2]);
        } finally {
            buf.release();
        }
    }
}
