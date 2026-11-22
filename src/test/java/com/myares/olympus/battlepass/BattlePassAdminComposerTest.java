package com.myares.olympus.battlepass;

import com.eu.habbo.messages.ServerMessage;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BattlePassAdminComposerTest {
    private static String readString(ByteBuf buf) {
        byte[] data = new byte[buf.readShort()];
        buf.readBytes(data);
        return new String(data, StandardCharsets.UTF_8);
    }

    private static ByteBuf body(int result, List<BattlePassSeason> seasons) {
        ServerMessage message = new ServerMessage(BattlePassManager.BATTLE_PASS_ADMIN);
        BattlePassAdminComposer.write(message, result, seasons);

        ByteBuf buf = message.get();
        assertEquals(buf.readableBytes() - 4, buf.readInt());
        assertEquals(BattlePassManager.BATTLE_PASS_ADMIN, buf.readShort());
        return buf;
    }

    @Test
    public void sendsTheOutcomeEvenWithNoSeason() {
        ByteBuf buf = body(BattlePassAdminComposer.REJECTED, Collections.<BattlePassSeason>emptyList());
        try {
            assertEquals(BattlePassAdminComposer.REJECTED, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void writesEveryFieldInTheOrderTheClientReads() {
        BattlePassSeason season = new BattlePassSeason(3, "Stagione 3", "Caffè e premi", 1000, 2000,
                Arrays.asList(
                        new BattlePassTier(11, 1, false, 400, BattlePassTier.REWARD_CREDITS, 100, 0, ""),
                        new BattlePassTier(12, 1, true, 450, BattlePassTier.REWARD_FURNI, 2, 0, "throne")),
                Collections.singletonList(new BattlePassTask(21, BattlePassTask.CHAT, "Fatti sentire", "Scrivi in chat.",
                        Arrays.asList(new BattlePassTask.Level(10, 50), new BattlePassTask.Level(50, 100)))));

        ByteBuf buf = body(BattlePassAdminComposer.SAVED, Collections.singletonList(season));
        try {
            assertEquals(BattlePassAdminComposer.SAVED, buf.readInt());
            assertEquals(1, buf.readInt());

            assertEquals(3, buf.readInt());
            assertEquals("Stagione 3", readString(buf));
            assertEquals("Caffè e premi", readString(buf));
            assertEquals(1000, buf.readInt());
            assertEquals(2000, buf.readInt());

            assertEquals(2, buf.readInt());

            assertEquals(11, buf.readInt());
            assertEquals(1, buf.readInt());
            assertFalse(buf.readBoolean());
            assertEquals(400, buf.readInt());
            assertEquals(BattlePassTier.REWARD_CREDITS, readString(buf));
            assertEquals(100, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals("", readString(buf));

            assertEquals(12, buf.readInt());
            assertEquals(1, buf.readInt());
            assertTrue(buf.readBoolean());
            assertEquals(450, buf.readInt());
            assertEquals(BattlePassTier.REWARD_FURNI, readString(buf));
            assertEquals(2, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals("throne", readString(buf));

            assertEquals(1, buf.readInt());
            assertEquals(21, buf.readInt());
            assertEquals(BattlePassTask.CHAT, readString(buf));
            assertEquals("Fatti sentire", readString(buf));
            assertEquals("Scrivi in chat.", readString(buf));
            assertEquals(2, buf.readInt());
            assertEquals(10, buf.readInt());
            assertEquals(50, buf.readInt());
            assertEquals(50, buf.readInt());
            assertEquals(100, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }
}
