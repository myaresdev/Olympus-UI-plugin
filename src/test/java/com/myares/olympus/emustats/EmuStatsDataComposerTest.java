package com.myares.olympus.emustats;

import com.eu.habbo.messages.ServerMessage;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EmuStatsDataComposerTest {
    private static String readString(ByteBuf buf) {
        byte[] data = new byte[buf.readShort()];
        buf.readBytes(data);
        return new String(data, StandardCharsets.UTF_8);
    }

    private static ByteBuf body(EmuStats.Snapshot snapshot) {
        ServerMessage message = new ServerMessage(EmuStats.DATA);
        EmuStatsDataComposer.write(message, snapshot);

        ByteBuf buf = message.get();
        assertEquals(buf.readableBytes() - 4, buf.readInt());
        assertEquals(EmuStats.DATA, buf.readShort());
        return buf;
    }

    @Test
    public void sendsOnlyTheRefusalWithoutASnapshot() {
        ByteBuf buf = body(null);
        try {
            assertFalse(buf.readBoolean());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void writesEveryFieldInTheOrderTheClientReads() {
        EmuStats.Snapshot snapshot = new EmuStats.Snapshot();
        snapshot.serverTimeSeconds = 1;
        snapshot.uptimeSeconds = 2;
        snapshot.memoryUsedMb = 3;
        snapshot.memoryMaxMb = 4;
        snapshot.memoryAllocatedMb = 5;
        snapshot.cpuLoadPermille = 6;
        snapshot.threads = 7;
        snapshot.players = 8;
        snapshot.peakPlayers = 9;
        snapshot.loadedRooms = 10;
        snapshot.sessions = 11;
        snapshot.peakSessions = 12;
        snapshot.poolActive = 13;
        snapshot.poolIdle = 14;
        snapshot.poolTotal = 15;
        snapshot.poolWaiting = 16;
        snapshot.poolMax = 17;
        snapshot.schedulerQueued = 18;
        snapshot.schedulerActive = 19;
        snapshot.schedulerPoolSize = 20;
        snapshot.schedulerCompleted = 21;
        snapshot.schedulerRunning = true;
        snapshot.gcCollections = 22;
        snapshot.gcTimeMs = 23;
        snapshot.gcCollectionsSinceLastSample = 24;
        snapshot.gcTimeSinceLastSampleMs = 25;
        snapshot.memoryHistory.add(new EmuStats.MemoryPoint(100, 101, 102));
        snapshot.users.add(new EmuStats.UserRow(200, "TestUser", "Owner", 201, 202));
        snapshot.rooms.add(new EmuStats.RoomRow(300, "Caffè", 301, 302));
        snapshot.wiredCapPerSecond = 500;
        snapshot.wired.add(new EmuStats.WiredRow(300, "Caffè", 400, true));

        ByteBuf buf = body(snapshot);
        try {
            assertTrue(buf.readBoolean());
            for (int expected = 1; expected <= 21; expected++) assertEquals(expected, buf.readInt());
            assertTrue(buf.readBoolean());
            for (int expected = 22; expected <= 25; expected++) assertEquals(expected, buf.readInt());

            assertEquals(1, buf.readInt());
            assertEquals(100, buf.readInt());
            assertEquals(101, buf.readInt());
            assertEquals(102, buf.readInt());

            assertEquals(1, buf.readInt());
            assertEquals(200, buf.readInt());
            assertEquals("TestUser", readString(buf));
            assertEquals("Owner", readString(buf));
            assertEquals(201, buf.readInt());
            assertEquals(202, buf.readInt());

            assertEquals(1, buf.readInt());
            assertEquals(300, buf.readInt());
            assertEquals("Caffè", readString(buf));
            assertEquals(301, buf.readInt());
            assertEquals(302, buf.readInt());

            assertEquals(500, buf.readInt());
            assertEquals(1, buf.readInt());
            assertEquals(300, buf.readInt());
            assertEquals("Caffè", readString(buf));
            assertEquals(400, buf.readInt());
            assertTrue(buf.readBoolean());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void spacesTheMemorySamplesTwoSecondsApart() {
        EmuStats.MemoryHistory history = new EmuStats.MemoryHistory();

        assertEquals(1, history.record(10_000, 100, 512).size());
        assertEquals(1, history.record(11_999, 110, 512).size());

        List<EmuStats.MemoryPoint> points = history.record(12_000, 120, 512);
        assertEquals(2, points.size());
        assertEquals(100, points.get(0).usedMb);
        assertEquals(12, points.get(1).timestampSeconds);
        assertEquals(120, points.get(1).usedMb);
    }

    @Test
    public void keepsOnlyTheLatestMemorySamples() {
        EmuStats.MemoryHistory history = new EmuStats.MemoryHistory();
        List<EmuStats.MemoryPoint> points = null;

        for (int i = 0; i < EmuStats.MemoryHistory.LIMIT + 5; i++) {
            points = history.record(i * EmuStats.MemoryHistory.MIN_SPACING_MS, i, 512);
        }

        assertEquals(EmuStats.MemoryHistory.LIMIT, points.size());
        assertEquals(5, points.get(0).usedMb);
        assertEquals(EmuStats.MemoryHistory.LIMIT + 4, points.get(points.size() - 1).usedMb);
    }
}
